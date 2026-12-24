package api

import (
	"bytes"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestMarginPosition_GivenValidLongRequest_WhenOpenedAdjustedAndClosed_ThenTracksCollateralLiquidationAndPnL(t *testing.T) {
	// Given
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	openPayload := `{"userId": 101, "asset": "BTC-USDT", "side": "LONG", "size": 1.0, "entryPrice": 50000.0, "leverage": 5.0, "marginMode": "ISOLATED"}`

	// When: open margin position
	w := httptest.NewRecorder()
	req, _ := http.NewRequest("POST", "/api/v1/margin/positions", bytes.NewBufferString(openPayload))
	req.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(w, req)

	// Then: position created with accurate collateral, borrowed amount, and liquidation price
	if w.Code != http.StatusCreated {
		t.Fatalf("Expected 201 Created, got %d: %s", w.Code, w.Body.String())
	}
	var opened MarginPosition
	if err := json.Unmarshal(w.Body.Bytes(), &opened); err != nil {
		t.Fatalf("Failed to unmarshal opened margin position: %v", err)
	}
	if opened.Collateral != 10000.0 || opened.BorrowedAmount != 40000.0 || opened.Status != "OPEN" {
		t.Fatalf("Unexpected opened position metrics: %+v", opened)
	}
	if opened.LiquidationPrice != 42500.0 {
		t.Errorf("Expected liquidationPrice 42500.0, got %f", opened.LiquidationPrice)
	}

	// When: list margin positions for user 101
	wList := httptest.NewRecorder()
	reqList, _ := http.NewRequest("GET", "/api/v1/margin/positions?userId=101", nil)
	engine.ServeHTTP(wList, reqList)
	if wList.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK on list, got %d", wList.Code)
	}

	// When: add collateral (+5000 USDT)
	wAdj := httptest.NewRecorder()
	reqAdj, _ := http.NewRequest("POST", "/api/v1/margin/positions/"+opened.PositionID+"/margin", bytes.NewBufferString(`{"deltaMargin": 5000.0}`))
	reqAdj.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(wAdj, reqAdj)
	if wAdj.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK on collateral adjust, got %d: %s", wAdj.Code, wAdj.Body.String())
	}
	var adjusted MarginPosition
	_ = json.Unmarshal(wAdj.Body.Bytes(), &adjusted)
	if adjusted.Collateral != 15000.0 || adjusted.LiquidationPrice >= opened.LiquidationPrice {
		t.Errorf("Expected increased collateral and lower liquidation price, got %+v", adjusted)
	}

	// When: close margin position at 55000.0
	wClose := httptest.NewRecorder()
	reqClose, _ := http.NewRequest("POST", "/api/v1/margin/positions/"+opened.PositionID+"/close", bytes.NewBufferString(`{"exitPrice": 55000.0}`))
	reqClose.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(wClose, reqClose)
	if wClose.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK on close, got %d: %s", wClose.Code, wClose.Body.String())
	}
	var closed MarginPosition
	_ = json.Unmarshal(wClose.Body.Bytes(), &closed)
	if closed.Status != "CLOSED" || closed.RealizedPnL != 5000.0 {
		t.Errorf("Expected CLOSED with PnL 5000.0, got %+v", closed)
	}
	if producer.createCalls != 2 {
		t.Errorf("Expected 2 Kafka order events (open + close), got %d", producer.createCalls)
	}
}

func TestMarginPosition_GivenInvalidInputsAndErrors_WhenInvoked_ThenReturnsAppropriateErrorStatus(t *testing.T) {
	// Given
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	// Exceeding dynamic max leverage
	w := httptest.NewRecorder()
	req, _ := http.NewRequest("POST", "/api/v1/margin/positions", bytes.NewBufferString(`{"userId":1,"asset":"BTC-USDT","side":"LONG","size":1,"entryPrice":50000,"leverage":25}`))
	req.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Errorf("Expected 400 for excessive leverage, got %d", w.Code)
	}

	// Invalid side
	w2 := httptest.NewRecorder()
	req2, _ := http.NewRequest("POST", "/api/v1/margin/positions", bytes.NewBufferString(`{"userId":1,"asset":"BTC-USDT","side":"HOLD","size":1,"entryPrice":50000,"leverage":2}`))
	req2.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(w2, req2)
	if w2.Code != http.StatusBadRequest {
		t.Errorf("Expected 400 for invalid side, got %d", w2.Code)
	}

	// Closing non-existent position returns 404
	w3 := httptest.NewRecorder()
	req3, _ := http.NewRequest("POST", "/api/v1/margin/positions/mgn_missing/close", bytes.NewBufferString(`{"exitPrice":50000}`))
	req3.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(w3, req3)
	if w3.Code != http.StatusNotFound {
		t.Errorf("Expected 404 for missing position, got %d", w3.Code)
	}

	// Producer failure returns 500
	failingRouter := NewRouter(&FakeOrderProducer{publishErr: errors.New("kafka down")}, wsHub)
	failingEngine := failingRouter.SetupRoutes()
	w4 := httptest.NewRecorder()
	req4, _ := http.NewRequest("POST", "/api/v1/margin/positions", bytes.NewBufferString(`{"userId":1,"asset":"BTC-USDT","side":"SHORT","size":1,"entryPrice":50000,"leverage":2}`))
	req4.Header.Set("Content-Type", "application/json")
	failingEngine.ServeHTTP(w4, req4)
	if w4.Code != http.StatusInternalServerError {
		t.Errorf("Expected 500 on producer failure, got %d", w4.Code)
	}
}

func TestFuturesPosition_GivenValidShortPerpetual_WhenOpenedFundedAndClosed_ThenCalculatesFundingAndPnL(t *testing.T) {
	// Given
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	openPayload := `{"userId": 202, "contract": "ETH-USDT-PERP", "contractType": "PERPETUAL", "side": "SHORT", "quantity": 10.0, "entryPrice": 3000.0, "leverage": 20.0, "marginMode": "CROSS"}`

	// When: open SHORT perpetual futures position
	w := httptest.NewRecorder()
	req, _ := http.NewRequest("POST", "/api/v1/futures/positions", bytes.NewBufferString(openPayload))
	req.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(w, req)

	// Then
	if w.Code != http.StatusCreated {
		t.Fatalf("Expected 201 Created, got %d: %s", w.Code, w.Body.String())
	}
	var opened FuturesPosition
	if err := json.Unmarshal(w.Body.Bytes(), &opened); err != nil {
		t.Fatalf("Failed to unmarshal futures position: %v", err)
	}
	if opened.NotionalValue != 30000.0 || opened.InitialMargin != 1500.0 || opened.Status != "OPEN" {
		t.Fatalf("Unexpected futures position: %+v", opened)
	}

	// When: apply positive funding rate (SHORT receives payment)
	wFund := httptest.NewRecorder()
	reqFund, _ := http.NewRequest("POST", "/api/v1/futures/positions/"+opened.PositionID+"/funding", bytes.NewBufferString(`{"markPrice": 2900.0, "fundingRate": 0.0005}`))
	reqFund.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(wFund, reqFund)
	if wFund.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK on funding, got %d: %s", wFund.Code, wFund.Body.String())
	}
	var funded FuturesPosition
	_ = json.Unmarshal(wFund.Body.Bytes(), &funded)
	// SHORT receives 10 * 2900 * 0.0005 = +14.5
	if funded.CumulativeFunding != 14.5 {
		t.Errorf("Expected cumulativeFunding 14.5, got %f", funded.CumulativeFunding)
	}

	// When: list futures positions
	wList := httptest.NewRecorder()
	reqList, _ := http.NewRequest("GET", "/api/v1/futures/positions?userId=202", nil)
	engine.ServeHTTP(wList, reqList)
	if wList.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK on list, got %d", wList.Code)
	}

	// When: close SHORT at 2800.0 -> price PnL = (3000 - 2800) * 10 = 2000 + 14.5 funding = 2014.5
	wClose := httptest.NewRecorder()
	reqClose, _ := http.NewRequest("POST", "/api/v1/futures/positions/"+opened.PositionID+"/close", bytes.NewBufferString(`{"exitPrice": 2800.0}`))
	reqClose.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(wClose, reqClose)
	if wClose.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK on close, got %d: %s", wClose.Code, wClose.Body.String())
	}
	var closed FuturesPosition
	_ = json.Unmarshal(wClose.Body.Bytes(), &closed)
	if closed.Status != "CLOSED" || closed.RealizedPnL != 2014.5 {
		t.Errorf("Expected CLOSED with RealizedPnL 2014.5, got %+v", closed)
	}
}

func TestFuturesPosition_GivenDynamicEnvConfig_WhenLoaded_ThenUsesConfiguredLimits(t *testing.T) {
	// Given
	t.Setenv("MAX_FUTURES_LEVERAGE", "25")
	t.Setenv("FUTURES_MAINTENANCE_MARGIN_RATIO", "0.01")
	t.Setenv("FUTURES_DEFAULT_FUNDING_RATE", "0.0002")

	// When
	cfg := LoadFuturesConfig()

	// Then
	if cfg.MaxLeverage != 25.0 || cfg.MaintenanceMarginRatio != 0.01 || cfg.DefaultFundingRate != 0.0002 {
		t.Errorf("Expected dynamic env config (25, 0.01, 0.0002), got %+v", cfg)
	}
}
