package api

import (
	"bytes"
	"errors"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strconv"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
)

type noopOrderProducer struct {
	err error
}

func (n *noopOrderProducer) PublishOrderCreated(string, int64, string, string, float64, float64) error {
	return n.err
}
func (n *noopOrderProducer) PublishOrderCancelled(string, int64, string) error {
	return n.err
}

func TestTradingApiEdgePathsForHighCoverage(t *testing.T) {
	gin.SetMode(gin.TestMode)
	t.Setenv("GATEWAY_TRUST_SECRET", "")
	t.Setenv("MARGIN_MAX_LEVERAGE", "bad-float")
	t.Setenv("MARGIN_MAINTENANCE_RATE", "0.05")
	t.Setenv("FUTURES_MAX_LEVERAGE", "50")
	t.Setenv("FUTURES_MAINTENANCE_RATE", "0.02")
	t.Setenv("FUTURES_FUNDING_RATE_BPS", "3")

	_ = LoadMarginConfig()
	_ = LoadFuturesConfig()

	app := NewRouter(&noopOrderProducer{}, NewWSHub()).SetupRoutes()

	// 1. Margin HTTP error paths
	req := httptest.NewRequest(http.MethodPost, "/api/v1/margin/positions", bytes.NewBufferString("{bad"))
	w := httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid margin json, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodGet, "/api/v1/margin/positions?userId=abc", nil)
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid margin userId, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/margin/positions/missing/margin", bytes.NewBufferString("{bad"))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid margin adjust json, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/margin/positions/missing/margin", bytes.NewBufferString(`{"deltaMargin":100}`))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest && w.Code != http.StatusNotFound {
		t.Fatalf("expected 400/404 for missing margin adjust, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/margin/positions/missing/close", bytes.NewBufferString("{bad"))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid margin close json, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/margin/positions/missing/close", bytes.NewBufferString(`{"exitPrice":50000}`))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest && w.Code != http.StatusNotFound {
		t.Fatalf("expected 400/404 for missing margin close, got %d", w.Code)
	}

	// Open SHORT margin position, exercise adjust/close error & success branches
	me := NewMarginEngine(LoadMarginConfig())
	pos, err := me.OpenPosition(OpenMarginPositionRequest{
		UserID:     9,
		Asset:      "BTC-USDT",
		Side:       "SHORT",
		Size:       1,
		EntryPrice: 50000,
		Leverage:   5,
	})
	if err != nil {
		t.Fatalf("open short margin failed: %v", err)
	}
	if _, err := me.AdjustCollateral(pos.PositionID, -999999); err == nil {
		t.Fatal("expected error removing more collateral than available")
	}
	if _, err := me.ClosePosition(pos.PositionID, 49000); err != nil {
		t.Fatalf("close short margin failed: %v", err)
	}
	if _, err := me.ClosePosition(pos.PositionID, 49000); err == nil {
		t.Fatal("expected error double-closing margin position")
	}
	if _, err := me.AdjustCollateral(pos.PositionID, 100); err == nil {
		t.Fatal("expected error adjusting closed margin position")
	}

	// 2. Futures HTTP error & success paths
	req = httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions", bytes.NewBufferString("{bad"))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid futures json, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions",
		bytes.NewBufferString(`{"userId":7,"contract":"ETH-PERP","side":"SHORT","quantity":2,"entryPrice":3000,"leverage":10,"marginMode":"ISOLATED"}`))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusCreated {
		t.Fatalf("expected 201 for valid futures open, got %d: %s", w.Code, w.Body.String())
	}

	req = httptest.NewRequest(http.MethodGet, "/api/v1/futures/positions?userId=bad", nil)
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid futures userId, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions/missing/funding", bytes.NewBufferString("{bad"))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid funding json, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions/missing/funding", bytes.NewBufferString(`{"markPrice":3100}`))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest && w.Code != http.StatusNotFound {
		t.Fatalf("expected 400/404 for missing futures funding, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions/missing/close", bytes.NewBufferString("{bad"))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("expected 400 for invalid futures close json, got %d", w.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions/missing/close", bytes.NewBufferString(`{"exitPrice":3100}`))
	w = httptest.NewRecorder()
	app.ServeHTTP(w, req)
	if w.Code != http.StatusBadRequest && w.Code != http.StatusNotFound {
		t.Fatalf("expected 400/404 for missing futures close, got %d", w.Code)
	}

	fe := NewFuturesEngine(LoadFuturesConfig())
	if _, err := fe.OpenPosition(OpenFuturesPositionRequest{UserID: 0}); err == nil {
		t.Fatal("expected validation error for empty futures request")
	}
	fPos, err := fe.OpenPosition(OpenFuturesPositionRequest{
		UserID: 7, Contract: "ETH-PERP", Side: "SHORT", Quantity: 2, EntryPrice: 3000, Leverage: 10, MarginMode: "CROSS",
	})
	if err != nil {
		t.Fatalf("open futures failed: %v", err)
	}
	rate := 0.0005
	if _, err := fe.ApplyFunding(fPos.PositionID, ApplyFundingRequest{MarkPrice: 3050, FundingRate: &rate}); err != nil {
		t.Fatalf("apply funding failed: %v", err)
	}
	if _, err := fe.ClosePosition(fPos.PositionID, 2950); err != nil {
		t.Fatalf("close futures failed: %v", err)
	}
	if _, err := fe.ClosePosition(fPos.PositionID, 2950); err == nil {
		t.Fatal("expected error double-closing futures position")
	}
	if _, err := fe.ApplyFunding(fPos.PositionID, ApplyFundingRequest{MarkPrice: 2950}); err == nil {
		t.Fatal("expected error funding closed futures position")
	}

	// 3. GatewayTrustMiddleware invalid timestamp & stale timestamp paths
	mw := GatewayTrustMiddleware("unit-test-trust-secret")
	protectedApp := gin.New()
	protectedApp.GET("/protected-check", mw, func(c *gin.Context) {
		c.Status(http.StatusOK)
	})

	badTsReq := httptest.NewRequest(http.MethodGet, "/protected-check", nil)
	badTsReq.Header.Set("X-Oenexa-User-Uuid", "uuid-1")
	badTsReq.Header.Set("X-Oenexa-User-Id", "1")
	badTsReq.Header.Set("X-Oenexa-User-Roles", "USER")
	badTsReq.Header.Set("X-Oenexa-Gateway-Timestamp", "not-a-number")
	badTsReq.Header.Set(HeaderGatewaySignature, "sig")
	w = httptest.NewRecorder()
	protectedApp.ServeHTTP(w, badTsReq)
	if w.Code != http.StatusUnauthorized {
		t.Fatalf("expected 401 for non-numeric timestamp, got %d", w.Code)
	}

	oldTsMs := time.Now().Add(-10 * time.Minute).UnixMilli()
	staleReq := httptest.NewRequest(http.MethodGet, "/protected-check", nil)
	staleReq.Header.Set("X-Oenexa-User-Uuid", "uuid-1")
	staleReq.Header.Set("X-Oenexa-User-Id", "1")
	staleReq.Header.Set("X-Oenexa-User-Roles", "USER")
	staleReq.Header.Set("X-Oenexa-Gateway-Timestamp", strconv.FormatInt(oldTsMs, 10))
	staleReq.Header.Set(HeaderGatewaySignature, SignGatewayIdentityHeaders("uuid-1", "1", "USER", oldTsMs, "unit-test-trust-secret"))
	w = httptest.NewRecorder()
	protectedApp.ServeHTTP(w, staleReq)
	if w.Code != http.StatusUnauthorized {
		t.Fatalf("expected 401 for stale timestamp, got %d", w.Code)
	}

	// 4. Failing producer on openFuturesPosition + corrupt position store JSON
	failApp := NewRouter(&noopOrderProducer{err: errors.New("kafka down")}, NewWSHub()).SetupRoutes()
	failReq := httptest.NewRequest(http.MethodPost, "/api/v1/futures/positions",
		bytes.NewBufferString(`{"userId":7,"contract":"ETH-PERP","side":"LONG","quantity":1,"entryPrice":3000,"leverage":5}`))
	w = httptest.NewRecorder()
	failApp.ServeHTTP(w, failReq)
	if w.Code != http.StatusInternalServerError {
		t.Fatalf("expected 500 when producer fails on futures open, got %d", w.Code)
	}

	tmpDir := t.TempDir()
	store := NewFilePositionStore(tmpDir, "test-hmac-key")
	_ = os.WriteFile(filepath.Join(tmpDir, "margin_positions.json"), []byte("{corrupt"), 0o600)
	if _, err := store.LoadMarginPositions(); err == nil {
		t.Fatal("expected error loading corrupt margin positions JSON")
	}
}
