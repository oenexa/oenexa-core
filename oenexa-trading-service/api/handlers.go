package api

import (
	"crypto/rand"
	"encoding/hex"
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
)

type OrderRequest struct {
	UserID int64   `json:"userId" binding:"required"`
	Asset  string  `json:"asset" binding:"required"`
	Side   string  `json:"side" binding:"required"`
	Size   float64 `json:"size" binding:"required,gt=0"`
	Price  float64 `json:"price" binding:"required,gt=0"`
}

type CancelOrderRequest struct {
	UserID int64  `json:"userId"`
	Asset  string `json:"asset"`
}

type OrderProducer interface {
	PublishOrderCreated(orderID string, userID int64, asset string, side string, size float64, price float64) error
	PublishOrderCancelled(orderID string, userID int64, asset string) error
}

type Router struct {
	producer      OrderProducer
	wsHub         *WSHub
	marginEngine  *MarginEngine
	futuresEngine *FuturesEngine
}

func NewRouter(producer OrderProducer, wsHub *WSHub) *Router {
	return &Router{
		producer:      producer,
		wsHub:         wsHub,
		marginEngine:  NewMarginEngine(LoadMarginConfig()),
		futuresEngine: NewFuturesEngine(LoadFuturesConfig()),
	}
}

func (r *Router) SetupRoutes() *gin.Engine {
	app := gin.Default()

	app.GET("/health", func(c *gin.Context) {
		c.JSON(http.StatusOK, gin.H{"status": "UP"})
	})

	// WebSocket Route
	app.GET("/ws", r.wsHub.HandleWS)

	trustAuth := GatewayTrustMiddleware(loadGatewayTrustSecret())

	api := app.Group("/api/v1/trading", trustAuth)
	{
		api.POST("/orders", r.createOrder)
		api.DELETE("/orders/:orderId", r.cancelOrder)
	}

	margin := app.Group("/api/v1/margin", trustAuth)
	{
		margin.POST("/positions", r.openMarginPosition)
		margin.GET("/positions", r.listMarginPositions)
		margin.POST("/positions/:positionId/margin", r.adjustMarginCollateral)
		margin.POST("/positions/:positionId/close", r.closeMarginPosition)
	}

	futures := app.Group("/api/v1/futures", trustAuth)
	{
		futures.POST("/positions", r.openFuturesPosition)
		futures.GET("/positions", r.listFuturesPositions)
		futures.POST("/positions/:positionId/funding", r.applyFuturesFunding)
		futures.POST("/positions/:positionId/close", r.closeFuturesPosition)
	}

	return app
}

func generateOrderID(userID int64) string {
	b := make([]byte, 8)
	_, _ = rand.Read(b)
	return fmt.Sprintf("ord_%d_%d_%s", userID, time.Now().UnixNano(), hex.EncodeToString(b))
}

func (r *Router) createOrder(c *gin.Context) {
	var req OrderRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}

	sideUpper := strings.ToUpper(strings.TrimSpace(req.Side))
	if sideUpper != "BUY" && sideUpper != "SELL" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "side must be BUY or SELL"})
		return
	}

	// Idempotency key support: if provided, can be correlated
	idempotencyKey := c.GetHeader("X-Idempotency-Key")

	orderID := generateOrderID(req.UserID)
	if idempotencyKey != "" {
		// Embed idempotency hash into order ID for end-to-end tracing
		orderID = fmt.Sprintf("ord_%d_%s", req.UserID, idempotencyKey)
	}

	// Publish to Kafka (wallet service and matching engine listen to this)
	err := r.producer.PublishOrderCreated(
		orderID,
		req.UserID,
		req.Asset,
		sideUpper,
		req.Size,
		req.Price,
	)

	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to process order"})
		return
	}

	c.JSON(http.StatusAccepted, gin.H{
		"message":   "Order accepted and queued for matching",
		"orderId":   orderID,
		"status":    "ACCEPTED",
		"timestamp": time.Now().UnixMilli(),
	})
}

func (r *Router) cancelOrder(c *gin.Context) {
	orderID := strings.TrimSpace(c.Param("orderId"))
	if orderID == "" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "orderId parameter is required"})
		return
	}

	// Optional query params or JSON body for user & asset identification
	var cancelReq CancelOrderRequest
	_ = c.ShouldBindJSON(&cancelReq)

	if cancelReq.UserID == 0 {
		if uidStr := c.Query("userId"); uidStr != "" {
			if uid, err := strconv.ParseInt(uidStr, 10, 64); err == nil {
				cancelReq.UserID = uid
			}
		}
	}
	if cancelReq.Asset == "" {
		cancelReq.Asset = c.Query("asset")
	}

	err := r.producer.PublishOrderCancelled(orderID, cancelReq.UserID, cancelReq.Asset)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to cancel order"})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"message":   "Order cancellation queued",
		"orderId":   orderID,
		"status":    "CANCEL_SUBMITTED",
		"timestamp": time.Now().UnixMilli(),
	})
}
