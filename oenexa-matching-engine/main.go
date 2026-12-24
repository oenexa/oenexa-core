package main

import (
	"log"
	"os"
	"strings"

	"github.com/oenexa/matching-engine/kafka"
	"github.com/oenexa/matching-engine/orderbook"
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

func main() {
	log.Println("Starting OENEXA Matching Engine...")

	kafkaBrokers := parseBrokers(getEnvOrDefault("KAFKA_BROKERS", "localhost:9092"))
	defaultSymbol := getEnvOrDefault("MATCHING_DEFAULT_SYMBOL", "BTC-USD")
	matchedTopic := getEnvOrDefault("KAFKA_ORDER_MATCHED_TOPIC", "trading.order.matched")
	createdTopic := getEnvOrDefault("KAFKA_ORDER_CREATED_TOPIC", "trading.order.created")
	consumerGroup := getEnvOrDefault("KAFKA_CONSUMER_GROUP", "oenexa-matching-engine-group")

	registry := orderbook.NewOrderBookRegistry(defaultSymbol)

	tradeProducer := kafka.NewTradeProducer(kafkaBrokers, matchedTopic)
	defer tradeProducer.Close()

	consumer := kafka.NewEventConsumer(
		kafkaBrokers,
		createdTopic,
		consumerGroup,
		registry,
		tradeProducer,
	)

	// Start consuming in a goroutine or block main
	consumer.Start()
}
