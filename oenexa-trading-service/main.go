package main

import (
	crand "crypto/rand"
	"fmt"
	"log"
	"math/big"
	"os"
	"strconv"
	"time"

	"github.com/oenexa/trading-service/api"
	"github.com/oenexa/trading-service/kafka"
)

func main() {
	log.Println("Starting OENEXA Trading Service...")

	kafkaBrokers := []string{"localhost:9092"}
	if broker := os.Getenv("KAFKA_BROKERS"); broker != "" {
		kafkaBrokers = []string{broker}
	}

	producer := kafka.NewEventProducer(kafkaBrokers, "trading.order.created")
	defer func() {
		if err := producer.Close(); err != nil {
			log.Printf("Error closing kafka producer: %v", err)
		}
	}()

	// Initialize and start WebSocket Hub
	wsHub := api.NewWSHub()
	go wsHub.Run()

	// Background ticker to simulate real-time price updates for UI testing
	go func() {
		price := 63163.11 // Starting BTC price
		for {
			time.Sleep(2 * time.Second)

			// Cryptographically safe random price delta between -100 and +100
			n, err := crand.Int(crand.Reader, big.NewInt(20000))
			if err == nil {
				delta := (float64(n.Int64()) / 100.0) - 100.0
				price += delta
			}

			wsHub.BroadcastData("ticker", "BTC", map[string]interface{}{
				"price":  price,
				"change": "+0.42%", // Mock change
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
