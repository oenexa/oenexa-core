package main

import (
	"encoding/json"
	"fmt"
	"log"
	"net/http"
	"os"
	"strconv"
	"strings"
	"time"

	"github.com/oenexa/trading-service/api"
	"github.com/oenexa/trading-service/kafka"
)

func getEnvOrDefault(key, fallback string) string {
	if v := strings.TrimSpace(os.Getenv(key)); v != "" {
		return v
	}
	return fallback
}

func parseBrokers(raw string) []string {
	parts := strings.Split(raw, ",")
	brokers := make([]string, 0, len(parts))
	for _, p := range parts {
		if trimmed := strings.TrimSpace(p); trimmed != "" {
			brokers = append(brokers, trimmed)
		}
	}
	if len(brokers) == 0 {
		return []string{"localhost:9092"}
	}
	return brokers
}

func fetchLiveTicker(client *http.Client, marketDataURL, symbol string) (float64, string, error) {
	endpoint := fmt.Sprintf("%s/api/v1/market/ticker?symbol=%s", strings.TrimRight(marketDataURL, "/"), symbol)
	resp, err := client.Get(endpoint)
	if err != nil {
		return 0, "", err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		return 0, "", fmt.Errorf("market data service returned status %d", resp.StatusCode)
	}

	var payload struct {
		Price            float64 `json:"price"`
		ChangePercent24h float64 `json:"changePercent24h"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&payload); err != nil {
		return 0, "", err
	}
	return payload.Price, fmt.Sprintf("%+.2f%%", payload.ChangePercent24h), nil
}

func main() {
	log.Println("Starting OENEXA Trading Service...")

	kafkaBrokers := parseBrokers(getEnvOrDefault("KAFKA_BROKERS", "localhost:9092"))
	orderTopic := getEnvOrDefault("KAFKA_ORDER_CREATED_TOPIC", "trading.order.created")
	marketDataURL := getEnvOrDefault("MARKET_DATA_SERVICE_URL", "http://localhost:8099")
	tickerSymbol := getEnvOrDefault("TICKER_SYMBOL", "BTC-USDT")
	tickerIntervalMs := 2000
	if rawInterval := os.Getenv("TICKER_INTERVAL_MS"); rawInterval != "" {
		if parsed, err := strconv.Atoi(rawInterval); err == nil && parsed >= 250 {
			tickerIntervalMs = parsed
		}
	}

	producer := kafka.NewEventProducer(kafkaBrokers, orderTopic)
	defer func() {
		if err := producer.Close(); err != nil {
			log.Printf("Error closing kafka producer: %v", err)
		}
	}()

	// Initialize and start WebSocket Hub
	wsHub := api.NewWSHub()
	go wsHub.Run()

	// Background ticker polling live market data service dynamically
	go func() {
		httpClient := &http.Client{Timeout: 2 * time.Second}
		baseAsset := strings.Split(tickerSymbol, "-")[0]
		ticker := time.NewTicker(time.Duration(tickerIntervalMs) * time.Millisecond)
		defer ticker.Stop()

		for range ticker.C {
			price, change, err := fetchLiveTicker(httpClient, marketDataURL, tickerSymbol)
			if err != nil {
				continue
			}
			wsHub.BroadcastData("ticker", baseAsset, map[string]interface{}{
				"symbol": tickerSymbol,
				"price":  price,
				"change": change,
			})
		}
	}()

	router := api.NewRouter(producer, wsHub)
	app := router.SetupRoutes()

	portNum := 8084
	if envPort := os.Getenv("PORT"); envPort != "" {
		if parsed, err := strconv.Atoi(envPort); err == nil && parsed > 0 && parsed <= 65535 {
			portNum = parsed
		}
	}

	addr := fmt.Sprintf(":%d", portNum)
	log.Printf("Trading Service running on port %d", portNum)
	if err := app.Run(addr); err != nil {
		log.Fatalf("Failed to run server: %v", err)
	}
}
