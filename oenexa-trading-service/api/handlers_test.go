package api

import (
	"bytes"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"net/url"
	"strings"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/gorilla/websocket"
)

func init() {
	gin.SetMode(gin.TestMode)
}

type FakeOrderProducer struct {
	publishErr       error
	cancelErr        error
	createCalls      int
	cancelCalls      int
	lastCancelID     string
	lastCancelUserID int64
}

func (m *FakeOrderProducer) PublishOrderCreated(orderID string, userID int64, asset string, side string, size float64, price float64) error {
	m.createCalls++
	return m.publishErr
}

func (m *FakeOrderProducer) PublishOrderCancelled(orderID string, userID int64, asset string) error {
	m.cancelCalls++
	m.lastCancelID = orderID
	m.lastCancelUserID = userID
	return m.cancelErr
}

func TestHealthEndpoint_GivenRunningService_WhenHealthChecked_ThenReturnsStatusUp(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("GET", "/health", nil)

	engine.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("Expected status 200, got %d", w.Code)
	}

	var body map[string]string
	if err := json.Unmarshal(w.Body.Bytes(), &body); err != nil {
		t.Fatalf("Failed to parse response body: %v", err)
	}
	if body["status"] != "UP" {
		t.Errorf("Expected status UP, got %s", body["status"])
	}
}

func TestCreateOrder_GivenInvalidPayloads_WhenSubmitted_ThenReturns400BadRequest(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	testCases := []struct {
		name       string
		payload    string
		expectCode int
	}{
		{
			name:       "Empty JSON",
			payload:    "{}",
			expectCode: http.StatusBadRequest,
		},
		{
			name:       "Missing asset",
			payload:    `{"userId": 1, "side": "BUY", "size": 1.0, "price": 50000.0}`,
			expectCode: http.StatusBadRequest,
		},
		{
			name:       "Negative size",
			payload:    `{"userId": 1, "asset": "BTC-USD", "side": "BUY", "size": -1.0, "price": 50000.0}`,
			expectCode: http.StatusBadRequest,
		},
		{
			name:       "Zero price",
			payload:    `{"userId": 1, "asset": "BTC-USD", "side": "BUY", "size": 1.0, "price": 0.0}`,
			expectCode: http.StatusBadRequest,
		},
		{
			name:       "Invalid side",
			payload:    `{"userId": 1, "asset": "BTC-USD", "side": "HOLD", "size": 1.0, "price": 50000.0}`,
			expectCode: http.StatusBadRequest,
		},
	}

	for _, tc := range testCases {
		t.Run(tc.name, func(t *testing.T) {
			w := httptest.NewRecorder()
			req, _ := http.NewRequest("POST", "/api/v1/trading/orders", bytes.NewBufferString(tc.payload))
			req.Header.Set("Content-Type", "application/json")

			engine.ServeHTTP(w, req)

			if w.Code != tc.expectCode {
				t.Errorf("Test %s: expected status %d, got %d", tc.name, tc.expectCode, w.Code)
			}
		})
	}
}

func TestCreateOrder_GivenValidOrderRequest_WhenSubmitted_ThenAcceptsOrderAndPublishesEvent(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	orderReq := OrderRequest{
		UserID: 42,
		Asset:  "BTC-USD",
		Side:   "BUY",
		Size:   0.75,
		Price:  49500.0,
	}
	body, _ := json.Marshal(orderReq)

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("POST", "/api/v1/trading/orders", bytes.NewBuffer(body))
	req.Header.Set("Content-Type", "application/json")

	engine.ServeHTTP(w, req)

	if w.Code != http.StatusAccepted {
		t.Fatalf("Expected status 202 Accepted, got %d. Body: %s", w.Code, w.Body.String())
	}

	var resp map[string]interface{}
	if err := json.Unmarshal(w.Body.Bytes(), &resp); err != nil {
		t.Fatalf("Failed to parse response: %v", err)
	}
	orderID, ok := resp["orderId"].(string)
	if !ok || orderID == "" || !strings.HasPrefix(orderID, "ord_42_") {
		t.Errorf("Expected valid orderId prefix 'ord_42_', got '%s'", orderID)
	}
	if producer.createCalls != 1 {
		t.Errorf("Expected 1 call to producer, got %d", producer.createCalls)
	}
}

func TestCreateOrder_GivenIdempotencyKey_WhenSubmitted_ThenDerivesDeterministicOrderID(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	orderReq := OrderRequest{
		UserID: 42,
		Asset:  "BTC-USD",
		Side:   "SELL",
		Size:   1.0,
		Price:  50000.0,
	}
	body, _ := json.Marshal(orderReq)

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("POST", "/api/v1/trading/orders", bytes.NewBuffer(body))
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("X-Idempotency-Key", "idemp-client-key-12345")

	engine.ServeHTTP(w, req)

	if w.Code != http.StatusAccepted {
		t.Fatalf("Expected status 202 Accepted, got %d", w.Code)
	}

	var resp map[string]interface{}
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	expectedID := "ord_42_idemp-client-key-12345"
	if resp["orderId"] != expectedID {
		t.Errorf("Expected orderId '%s', got '%v'", expectedID, resp["orderId"])
	}
}

func TestCancelOrder_GivenValidOrderID_WhenDeleteCalled_ThenPublishesCancellation(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("DELETE", "/api/v1/trading/orders/ord_test_999?userId=42&asset=BTC-USD", nil)

	engine.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("Expected status 200 OK, got %d", w.Code)
	}

	var resp map[string]interface{}
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp["status"] != "CANCEL_SUBMITTED" {
		t.Errorf("Expected status CANCEL_SUBMITTED, got %v", resp["status"])
	}
	if producer.cancelCalls != 1 {
		t.Errorf("Expected 1 cancel call, got %d", producer.cancelCalls)
	}
	if producer.lastCancelID != "ord_test_999" || producer.lastCancelUserID != 42 {
		t.Errorf("Unexpected cancel params recorded: id=%s, user=%d", producer.lastCancelID, producer.lastCancelUserID)
	}
}

func TestCancelOrder_GivenFailingProducer_WhenDeleteCalled_ThenReturns500(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{cancelErr: errors.New("kafka error")}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("DELETE", "/api/v1/trading/orders/ord_test_fail", nil)

	engine.ServeHTTP(w, req)

	if w.Code != http.StatusInternalServerError {
		t.Errorf("Expected status 500, got %d", w.Code)
	}
}

func TestCreateOrder_GivenFailingProducer_WhenOrderSubmitted_ThenReturns500InternalServerError(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{publishErr: errors.New("kafka connection failure")}

	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	orderReq := OrderRequest{
		UserID: 42,
		Asset:  "BTC-USD",
		Side:   "BUY",
		Size:   1.0,
		Price:  50000.0,
	}
	body, _ := json.Marshal(orderReq)

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("POST", "/api/v1/trading/orders", bytes.NewBuffer(body))
	req.Header.Set("Content-Type", "application/json")

	engine.ServeHTTP(w, req)

	if w.Code != http.StatusInternalServerError {
		t.Errorf("Expected status 500, got %d", w.Code)
	}
}

func TestWSHub_GivenConnectedClient_WhenDataBroadcast_ThenDeliversPayloadAndHandlesDisconnect(t *testing.T) {
	wsHub := NewWSHub()
	go wsHub.Run()

	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	server := httptest.NewServer(engine)
	defer server.Close()

	u, _ := url.Parse(server.URL)
	u.Scheme = "ws"
	u.Path = "/ws"

	wsConn, _, err := websocket.DefaultDialer.Dial(u.String(), nil)
	if err != nil {
		t.Fatalf("Failed to dial websocket: %v", err)
	}

	time.Sleep(50 * time.Millisecond)

	wsHub.BroadcastData("trade", "BTC-USD", map[string]interface{}{"price": 50000.0, "size": 0.5})

	_ = wsConn.SetReadDeadline(time.Now().Add(2 * time.Second))
	msgType, message, err := wsConn.ReadMessage()
	if err != nil {
		t.Fatalf("Failed to read WS message: %v", err)
	}
	if msgType != websocket.TextMessage {
		t.Errorf("Expected text message type, got %d", msgType)
	}

	var md MarketData
	if err := json.Unmarshal(message, &md); err != nil {
		t.Fatalf("Failed to parse MarketData: %v", err)
	}
	if md.Type != "trade" || md.Asset != "BTC-USD" {
		t.Errorf("Unexpected MarketData: %+v", md)
	}

	err = wsConn.WriteMessage(websocket.TextMessage, []byte("ping"))
	if err != nil {
		t.Errorf("Failed to write to WS: %v", err)
	}

	_ = wsConn.Close()
	time.Sleep(50 * time.Millisecond)
}

func TestWS_GivenNonWebsocketRequest_WhenAccessingWsRoute_ThenReturns400UpgradeError(t *testing.T) {
	wsHub := NewWSHub()
	producer := &FakeOrderProducer{}
	router := NewRouter(producer, wsHub)
	engine := router.SetupRoutes()

	w := httptest.NewRecorder()
	req, _ := http.NewRequest("GET", "/ws", nil)
	engine.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("Expected status 400 for invalid upgrade, got %d", w.Code)
	}
}
