package api

import (
	"crypto/rand"
	"encoding/hex"
	"fmt"
	"math"
	"net/http"
	"os"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
)

// MarginConfig holds dynamic risk limits for margin trading.
type MarginConfig struct {
	MaxLeverage            float64
	MaintenanceMarginRatio float64
}

// LoadMarginConfig reads dynamic margin risk parameters from environment variables.
func LoadMarginConfig() MarginConfig {
	maxLev := parseEnvFloat("MAX_MARGIN_LEVERAGE", 10.0)
	if maxLev < 1.0 {
		maxLev = 10.0
	}
	maintRatio := parseEnvFloat("MAINTENANCE_MARGIN_RATIO", 0.05)
	if maintRatio <= 0 || maintRatio >= 1.0 {
		maintRatio = 0.05
	}
	return MarginConfig{
		MaxLeverage:            maxLev,
		MaintenanceMarginRatio: maintRatio,
	}
}

func parseEnvFloat(key string, fallback float64) float64 {
	raw := strings.TrimSpace(os.Getenv(key))
	if raw == "" {
		return fallback
	}
	v, err := strconv.ParseFloat(raw, 64)
	if err != nil {
		return fallback
	}
	return v
}

type OpenMarginPositionRequest struct {
	UserID     int64   `json:"userId" binding:"required"`
	Asset      string  `json:"asset" binding:"required"`
	Side       string  `json:"side" binding:"required"` // LONG or SHORT
	Size       float64 `json:"size" binding:"required,gt=0"`
	EntryPrice float64 `json:"entryPrice" binding:"required,gt=0"`
	Leverage   float64 `json:"leverage" binding:"required,gt=0"`
	MarginMode string  `json:"marginMode"` // ISOLATED (default) or CROSS
}

type AdjustMarginRequest struct {
	DeltaMargin float64 `json:"deltaMargin" binding:"required"`
}

type ClosePositionRequest struct {
	ExitPrice float64 `json:"exitPrice" binding:"required,gt=0"`
}

type MarginPosition struct {
	PositionID        string  `json:"positionId"`
	UserID            int64   `json:"userId"`
	Asset             string  `json:"asset"`
	Side              string  `json:"side"`
	MarginMode        string  `json:"marginMode"`
	Size              float64 `json:"size"`
	EntryPrice        float64 `json:"entryPrice"`
	Leverage          float64 `json:"leverage"`
	NotionalValue     float64 `json:"notionalValue"`
	Collateral        float64 `json:"collateral"`
	BorrowedAmount    float64 `json:"borrowedAmount"`
	LiquidationPrice  float64 `json:"liquidationPrice"`
	MaintenanceMargin float64 `json:"maintenanceMargin"`
	RealizedPnL       float64 `json:"realizedPnl"`
	Status            string  `json:"status"`
	OpenedAt          int64   `json:"openedAt"`
	ClosedAt          int64   `json:"closedAt,omitempty"`
}

type MarginEngine struct {
	mu        sync.RWMutex
	config    MarginConfig
	positions map[string]*MarginPosition
}

func NewMarginEngine(cfg MarginConfig) *MarginEngine {
	return &MarginEngine{
		config:    cfg,
		positions: make(map[string]*MarginPosition),
	}
}

func generatePositionID(prefix string, userID int64) string {
	b := make([]byte, 6)
	_, _ = rand.Read(b)
	return fmt.Sprintf("%s_%d_%d_%s", prefix, userID, time.Now().UnixNano(), hex.EncodeToString(b))
}

func roundTo(val float64, decimals int) float64 {
	factor := math.Pow(10, float64(decimals))
	return math.Round(val*factor) / factor
}

func computeMarginLiquidationPrice(side string, entryPrice, leverage, maintRatio float64) float64 {
	if side == "LONG" {
		liq := entryPrice * (1.0 - (1.0 / leverage) + maintRatio)
		if liq < 0 {
			return 0
		}
		return roundTo(liq, 4)
	}
	liq := entryPrice * (1.0 + (1.0 / leverage) - maintRatio)
	return roundTo(liq, 4)
}

func (e *MarginEngine) OpenPosition(req OpenMarginPositionRequest) (*MarginPosition, error) {
	side := strings.ToUpper(strings.TrimSpace(req.Side))
	if side != "LONG" && side != "SHORT" {
		return nil, fmt.Errorf("side must be LONG or SHORT")
	}
	if req.Leverage < 1.0 || req.Leverage > e.config.MaxLeverage {
		return nil, fmt.Errorf("leverage must be between 1 and %.2f", e.config.MaxLeverage)
	}
	mode := strings.ToUpper(strings.TrimSpace(req.MarginMode))
	if mode == "" {
		mode = "ISOLATED"
	}
	if mode != "ISOLATED" && mode != "CROSS" {
		return nil, fmt.Errorf("marginMode must be ISOLATED or CROSS")
	}

	notional := roundTo(req.Size*req.EntryPrice, 4)
	collateral := roundTo(notional/req.Leverage, 4)
	borrowed := roundTo(notional-collateral, 4)
	maintMargin := roundTo(notional*e.config.MaintenanceMarginRatio, 4)
	liqPrice := computeMarginLiquidationPrice(side, req.EntryPrice, req.Leverage, e.config.MaintenanceMarginRatio)

	pos := &MarginPosition{
		PositionID:        generatePositionID("mgn", req.UserID),
		UserID:            req.UserID,
		Asset:             strings.ToUpper(strings.TrimSpace(req.Asset)),
		Side:              side,
		MarginMode:        mode,
		Size:              req.Size,
		EntryPrice:        req.EntryPrice,
		Leverage:          req.Leverage,
		NotionalValue:     notional,
		Collateral:        collateral,
		BorrowedAmount:    borrowed,
		LiquidationPrice:  liqPrice,
		MaintenanceMargin: maintMargin,
		Status:            "OPEN",
		OpenedAt:          time.Now().UnixMilli(),
	}

	e.mu.Lock()
	e.positions[pos.PositionID] = pos
	e.mu.Unlock()

	copyPos := *pos
	return &copyPos, nil
}

func (e *MarginEngine) ListPositions(userID int64) []MarginPosition {
	e.mu.RLock()
	defer e.mu.RUnlock()

	out := make([]MarginPosition, 0, len(e.positions))
	for _, pos := range e.positions {
		if userID == 0 || pos.UserID == userID {
			out = append(out, *pos)
		}
	}
	return out
}

func (e *MarginEngine) AdjustCollateral(positionID string, delta float64) (*MarginPosition, error) {
	e.mu.Lock()
	defer e.mu.Unlock()

	pos, ok := e.positions[positionID]
	if !ok {
		return nil, fmt.Errorf("margin position not found: %s", positionID)
	}
	if pos.Status != "OPEN" {
		return nil, fmt.Errorf("cannot adjust collateral for %s position", pos.Status)
	}
	newCollateral := roundTo(pos.Collateral+delta, 4)
	if newCollateral < pos.MaintenanceMargin {
		return nil, fmt.Errorf("collateral cannot fall below maintenance margin %.4f", pos.MaintenanceMargin)
	}
	pos.Collateral = newCollateral
	pos.BorrowedAmount = roundTo(math.Max(0, pos.NotionalValue-newCollateral), 4)
	effectiveLeverage := pos.NotionalValue / pos.Collateral
	pos.LiquidationPrice = computeMarginLiquidationPrice(pos.Side, pos.EntryPrice, effectiveLeverage, e.config.MaintenanceMarginRatio)

	copyPos := *pos
	return &copyPos, nil
}

func (e *MarginEngine) ClosePosition(positionID string, exitPrice float64) (*MarginPosition, error) {
	e.mu.Lock()
	defer e.mu.Unlock()

	pos, ok := e.positions[positionID]
	if !ok {
		return nil, fmt.Errorf("margin position not found: %s", positionID)
	}
	if pos.Status != "OPEN" {
		return nil, fmt.Errorf("margin position is already %s", pos.Status)
	}

	var pnl float64
	if pos.Side == "LONG" {
		pnl = (exitPrice - pos.EntryPrice) * pos.Size
	} else {
		pnl = (pos.EntryPrice - exitPrice) * pos.Size
	}
	pos.RealizedPnL = roundTo(pnl, 4)
	pos.Status = "CLOSED"
	pos.ClosedAt = time.Now().UnixMilli()

	copyPos := *pos
	return &copyPos, nil
}

func (r *Router) openMarginPosition(c *gin.Context) {
	var req OpenMarginPositionRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	pos, err := r.marginEngine.OpenPosition(req)
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}

	orderSide := "BUY"
	if pos.Side == "SHORT" {
		orderSide = "SELL"
	}
	if err := r.producer.PublishOrderCreated(pos.PositionID, pos.UserID, pos.Asset, orderSide, pos.Size, pos.EntryPrice); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to publish margin order event"})
		return
	}

	c.JSON(http.StatusCreated, pos)
}

func (r *Router) listMarginPositions(c *gin.Context) {
	var userID int64
	if raw := c.Query("userId"); raw != "" {
		parsed, err := strconv.ParseInt(raw, 10, 64)
		if err != nil || parsed < 0 {
			c.JSON(http.StatusBadRequest, gin.H{"error": "invalid userId query parameter"})
			return
		}
		userID = parsed
	}
	c.JSON(http.StatusOK, gin.H{"positions": r.marginEngine.ListPositions(userID)})
}

func (r *Router) adjustMarginCollateral(c *gin.Context) {
	positionID := strings.TrimSpace(c.Param("positionId"))
	var req AdjustMarginRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	pos, err := r.marginEngine.AdjustCollateral(positionID, req.DeltaMargin)
	if err != nil {
		status := http.StatusBadRequest
		if strings.Contains(err.Error(), "not found") {
			status = http.StatusNotFound
		}
		c.JSON(status, gin.H{"error": err.Error()})
		return
	}
	c.JSON(http.StatusOK, pos)
}

func (r *Router) closeMarginPosition(c *gin.Context) {
	positionID := strings.TrimSpace(c.Param("positionId"))
	var req ClosePositionRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	pos, err := r.marginEngine.ClosePosition(positionID, req.ExitPrice)
	if err != nil {
		status := http.StatusBadRequest
		if strings.Contains(err.Error(), "not found") {
			status = http.StatusNotFound
		}
		c.JSON(status, gin.H{"error": err.Error()})
		return
	}

	closeSide := "SELL"
	if pos.Side == "SHORT" {
		closeSide = "BUY"
	}
	if err := r.producer.PublishOrderCreated(pos.PositionID+"_close", pos.UserID, pos.Asset, closeSide, pos.Size, req.ExitPrice); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to publish margin close event"})
		return
	}

	c.JSON(http.StatusOK, pos)
}
