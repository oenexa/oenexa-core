package api

import (
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
)

// FuturesConfig holds dynamic risk and funding parameters for futures contracts.
type FuturesConfig struct {
	MaxLeverage            float64
	MaintenanceMarginRatio float64
	DefaultFundingRate     float64
}

// LoadFuturesConfig reads dynamic futures parameters from environment variables.
func LoadFuturesConfig() FuturesConfig {
	maxLev := parseEnvFloat("MAX_FUTURES_LEVERAGE", 50.0)
	if maxLev < 1.0 {
		maxLev = 50.0
	}
	maintRatio := parseEnvFloat("FUTURES_MAINTENANCE_MARGIN_RATIO", 0.005)
	if maintRatio <= 0 || maintRatio >= 1.0 {
		maintRatio = 0.005
	}
	fundingRate := parseEnvFloat("FUTURES_DEFAULT_FUNDING_RATE", 0.0001)
	return FuturesConfig{
		MaxLeverage:            maxLev,
		MaintenanceMarginRatio: maintRatio,
		DefaultFundingRate:     fundingRate,
	}
}

type OpenFuturesPositionRequest struct {
	UserID       int64   `json:"userId" binding:"required"`
	Contract     string  `json:"contract" binding:"required"` // e.g. BTC-USDT-PERP
	ContractType string  `json:"contractType"`                // PERPETUAL (default) or QUARTERLY
	Side         string  `json:"side" binding:"required"`     // LONG or SHORT
	Quantity     float64 `json:"quantity" binding:"required,gt=0"`
	EntryPrice   float64 `json:"entryPrice" binding:"required,gt=0"`
	Leverage     float64 `json:"leverage" binding:"required,gt=0"`
	MarginMode   string  `json:"marginMode"` // ISOLATED (default) or CROSS
}

type ApplyFundingRequest struct {
	MarkPrice   float64  `json:"markPrice" binding:"required,gt=0"`
	FundingRate *float64 `json:"fundingRate"`
}

type FuturesPosition struct {
	PositionID        string  `json:"positionId"`
	UserID            int64   `json:"userId"`
	Contract          string  `json:"contract"`
	ContractType      string  `json:"contractType"`
	Side              string  `json:"side"`
	MarginMode        string  `json:"marginMode"`
	Quantity          float64 `json:"quantity"`
	EntryPrice        float64 `json:"entryPrice"`
	MarkPrice         float64 `json:"markPrice"`
	Leverage          float64 `json:"leverage"`
	NotionalValue     float64 `json:"notionalValue"`
	InitialMargin     float64 `json:"initialMargin"`
	MaintenanceMargin float64 `json:"maintenanceMargin"`
	LiquidationPrice  float64 `json:"liquidationPrice"`
	CumulativeFunding float64 `json:"cumulativeFunding"`
	RealizedPnL       float64 `json:"realizedPnl"`
	Status            string  `json:"status"`
	OpenedAt          int64   `json:"openedAt"`
	ClosedAt          int64   `json:"closedAt,omitempty"`
}

type FuturesEngine struct {
	mu        sync.RWMutex
	config    FuturesConfig
	positions map[string]*FuturesPosition
}

func NewFuturesEngine(cfg FuturesConfig) *FuturesEngine {
	return &FuturesEngine{
		config:    cfg,
		positions: make(map[string]*FuturesPosition),
	}
}

func (e *FuturesEngine) OpenPosition(req OpenFuturesPositionRequest) (*FuturesPosition, error) {
	side := strings.ToUpper(strings.TrimSpace(req.Side))
	if side != "LONG" && side != "SHORT" {
		return nil, fmt.Errorf("side must be LONG or SHORT")
	}
	if req.Leverage < 1.0 || req.Leverage > e.config.MaxLeverage {
		return nil, fmt.Errorf("leverage must be between 1 and %.2f", e.config.MaxLeverage)
	}
	contractType := strings.ToUpper(strings.TrimSpace(req.ContractType))
	if contractType == "" {
		contractType = "PERPETUAL"
	}
	if contractType != "PERPETUAL" && contractType != "QUARTERLY" {
		return nil, fmt.Errorf("contractType must be PERPETUAL or QUARTERLY")
	}
	marginMode := strings.ToUpper(strings.TrimSpace(req.MarginMode))
	if marginMode == "" {
		marginMode = "ISOLATED"
	}
	if marginMode != "ISOLATED" && marginMode != "CROSS" {
		return nil, fmt.Errorf("marginMode must be ISOLATED or CROSS")
	}

	notional := roundTo(req.Quantity*req.EntryPrice, 4)
	initialMargin := roundTo(notional/req.Leverage, 4)
	maintMargin := roundTo(notional*e.config.MaintenanceMarginRatio, 4)
	liqPrice := computeMarginLiquidationPrice(side, req.EntryPrice, req.Leverage, e.config.MaintenanceMarginRatio)

	pos := &FuturesPosition{
		PositionID:        generatePositionID("fut", req.UserID),
		UserID:            req.UserID,
		Contract:          strings.ToUpper(strings.TrimSpace(req.Contract)),
		ContractType:      contractType,
		Side:              side,
		MarginMode:        marginMode,
		Quantity:          req.Quantity,
		EntryPrice:        req.EntryPrice,
		MarkPrice:         req.EntryPrice,
		Leverage:          req.Leverage,
		NotionalValue:     notional,
		InitialMargin:     initialMargin,
		MaintenanceMargin: maintMargin,
		LiquidationPrice:  liqPrice,
		Status:            "OPEN",
		OpenedAt:          time.Now().UnixMilli(),
	}

	e.mu.Lock()
	e.positions[pos.PositionID] = pos
	e.mu.Unlock()

	copyPos := *pos
	return &copyPos, nil
}

func (e *FuturesEngine) ListPositions(userID int64) []FuturesPosition {
	e.mu.RLock()
	defer e.mu.RUnlock()

	out := make([]FuturesPosition, 0, len(e.positions))
	for _, pos := range e.positions {
		if userID == 0 || pos.UserID == userID {
			out = append(out, *pos)
		}
	}
	return out
}

// ApplyFunding settles a periodic funding interval against a perpetual position.
// Positive funding rate: LONG pays SHORT; negative funding rate: SHORT pays LONG.
func (e *FuturesEngine) ApplyFunding(positionID string, req ApplyFundingRequest) (*FuturesPosition, error) {
	e.mu.Lock()
	defer e.mu.Unlock()

	pos, ok := e.positions[positionID]
	if !ok {
		return nil, fmt.Errorf("futures position not found: %s", positionID)
	}
	if pos.Status != "OPEN" {
		return nil, fmt.Errorf("cannot apply funding to %s position", pos.Status)
	}
	rate := e.config.DefaultFundingRate
	if req.FundingRate != nil {
		rate = *req.FundingRate
	}

	pos.MarkPrice = req.MarkPrice
	positionNotional := pos.Quantity * req.MarkPrice
	payment := positionNotional * rate
	if pos.Side == "LONG" {
		payment = -payment
	}
	pos.CumulativeFunding = roundTo(pos.CumulativeFunding+payment, 6)

	copyPos := *pos
	return &copyPos, nil
}

func (e *FuturesEngine) ClosePosition(positionID string, exitPrice float64) (*FuturesPosition, error) {
	e.mu.Lock()
	defer e.mu.Unlock()

	pos, ok := e.positions[positionID]
	if !ok {
		return nil, fmt.Errorf("futures position not found: %s", positionID)
	}
	if pos.Status != "OPEN" {
		return nil, fmt.Errorf("futures position is already %s", pos.Status)
	}

	var pricePnl float64
	if pos.Side == "LONG" {
		pricePnl = (exitPrice - pos.EntryPrice) * pos.Quantity
	} else {
		pricePnl = (pos.EntryPrice - exitPrice) * pos.Quantity
	}
	pos.MarkPrice = exitPrice
	pos.RealizedPnL = roundTo(pricePnl+pos.CumulativeFunding, 4)
	pos.Status = "CLOSED"
	pos.ClosedAt = time.Now().UnixMilli()

	copyPos := *pos
	return &copyPos, nil
}

func (r *Router) openFuturesPosition(c *gin.Context) {
	var req OpenFuturesPositionRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	pos, err := r.futuresEngine.OpenPosition(req)
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}

	orderSide := "BUY"
	if pos.Side == "SHORT" {
		orderSide = "SELL"
	}
	if err := r.producer.PublishOrderCreated(pos.PositionID, pos.UserID, pos.Contract, orderSide, pos.Quantity, pos.EntryPrice); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to publish futures order event"})
		return
	}

	c.JSON(http.StatusCreated, pos)
}

func (r *Router) listFuturesPositions(c *gin.Context) {
	var userID int64
	if raw := c.Query("userId"); raw != "" {
		parsed, err := strconv.ParseInt(raw, 10, 64)
		if err != nil || parsed < 0 {
			c.JSON(http.StatusBadRequest, gin.H{"error": "invalid userId query parameter"})
			return
		}
		userID = parsed
	}
	c.JSON(http.StatusOK, gin.H{"positions": r.futuresEngine.ListPositions(userID)})
}

func (r *Router) applyFuturesFunding(c *gin.Context) {
	positionID := strings.TrimSpace(c.Param("positionId"))
	var req ApplyFundingRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	pos, err := r.futuresEngine.ApplyFunding(positionID, req)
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

func (r *Router) closeFuturesPosition(c *gin.Context) {
	positionID := strings.TrimSpace(c.Param("positionId"))
	var req ClosePositionRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	pos, err := r.futuresEngine.ClosePosition(positionID, req.ExitPrice)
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
	if err := r.producer.PublishOrderCreated(pos.PositionID+"_close", pos.UserID, pos.Contract, closeSide, pos.Quantity, req.ExitPrice); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to publish futures close event"})
		return
	}

	c.JSON(http.StatusOK, pos)
}
