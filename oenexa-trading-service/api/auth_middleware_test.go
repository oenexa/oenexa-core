package api

import (
	"bytes"
	"net/http"
	"net/http/httptest"
	"strconv"
	"testing"
	"time"
)

func TestGatewayTrustMiddleware_GivenConfiguredTrustSecret_WhenRequestsArrive_ThenEnforcesSignedHeaders(t *testing.T) {
	// Given
	secret := "oenexa-test-gateway-hmac-secret-256"
	t.Setenv("OENEXA_GATEWAY_TRUST_SECRET", secret)

	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	// 1. Unsigned request to /api/v1/trading/orders -> 401
	wUnauth := httptest.NewRecorder()
	reqUnauth, _ := http.NewRequest("POST", "/api/v1/trading/orders", bytes.NewBufferString(`{"userId":1,"asset":"BTC-USDT","side":"BUY","size":1,"price":50000}`))
	reqUnauth.Header.Set("Content-Type", "application/json")
	engine.ServeHTTP(wUnauth, reqUnauth)
	if wUnauth.Code != http.StatusUnauthorized {
		t.Fatalf("Expected 401 for unsigned request, got %d", wUnauth.Code)
	}

	// 2. Tampered signature -> 401
	nowMs := time.Now().UnixMilli()
	wBadSig := httptest.NewRecorder()
	reqBadSig, _ := http.NewRequest("GET", "/api/v1/margin/positions", nil)
	reqBadSig.Header.Set("X-Oenexa-Sub", "user-uuid-1")
	reqBadSig.Header.Set("X-User-Id", "trader@oenexa.com")
	reqBadSig.Header.Set("X-User-Roles", "ROLE_TRADER")
	reqBadSig.Header.Set(HeaderGatewayTimestamp, strconv.FormatInt(nowMs, 10))
	reqBadSig.Header.Set(HeaderGatewaySignature, "deadbeef")
	engine.ServeHTTP(wBadSig, reqBadSig)
	if wBadSig.Code != http.StatusUnauthorized {
		t.Fatalf("Expected 401 for tampered signature, got %d", wBadSig.Code)
	}

	// 3. Valid gateway-signed headers -> 200 OK
	validSig := SignGatewayIdentityHeaders("user-uuid-1", "trader@oenexa.com", "ROLE_TRADER", nowMs, secret)
	wOk := httptest.NewRecorder()
	reqOk, _ := http.NewRequest("GET", "/api/v1/margin/positions", nil)
	reqOk.Header.Set("X-Oenexa-Sub", "user-uuid-1")
	reqOk.Header.Set("X-User-Id", "trader@oenexa.com")
	reqOk.Header.Set("X-User-Roles", "ROLE_TRADER")
	reqOk.Header.Set(HeaderGatewayTimestamp, strconv.FormatInt(nowMs, 10))
	reqOk.Header.Set(HeaderGatewaySignature, validSig)
	engine.ServeHTTP(wOk, reqOk)
	if wOk.Code != http.StatusOK {
		t.Fatalf("Expected 200 OK for validly signed request, got %d: %s", wOk.Code, wOk.Body.String())
	}
}
