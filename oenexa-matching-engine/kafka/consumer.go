package kafka

import (
	"context"
	"encoding/json"
	"log"
	"strings"

	"github.com/oenexa/matching-engine/orderbook"
	"github.com/segmentio/kafka-go"
)

type OrderEventType string

const (
	EventOrderCreated   OrderEventType = "ORDER_CREATED"
	EventOrderCancelled OrderEventType = "ORDER_CANCELLED"
)

type OrderEventPayload struct {
	EventType OrderEventType `json:"eventType,omitempty"`
	OrderID   string         `json:"orderId"`
	UserID    int64          `json:"userId"`
	Asset     string         `json:"asset"`
	Side      string         `json:"side"`
	Size      float64        `json:"size"`
	Price     float64        `json:"price"`
	Timestamp int64          `json:"timestamp"`
}

type EventConsumer struct {
	reader   *kafka.Reader
	producer *TradeProducer
	registry *orderbook.OrderBookRegistry
}

func NewEventConsumer(brokers []string, topic string, groupID string, registry *orderbook.OrderBookRegistry, producer *TradeProducer) *EventConsumer {
	r := kafka.NewReader(kafka.ReaderConfig{
		Brokers:  brokers,
		GroupID:  groupID,
		Topic:    topic,
		MinBytes: 10e3,
		MaxBytes: 10e6,
	})
	return &EventConsumer{reader: r, producer: producer, registry: registry}
}

func (c *EventConsumer) Start() {
	log.Println("Starting Matching Engine Kafka consumer...")
	for {
		m, err := c.reader.ReadMessage(context.Background())
		if err != nil {
			log.Printf("Error reading message: %v\n", err)
			continue
		}

		var payload OrderEventPayload
		if err := json.Unmarshal(m.Value, &payload); err != nil {
			log.Printf("Failed to unmarshal event payload: %v\n", err)
			continue
		}

		log.Printf("Matching Engine received event: %+v\n", payload)

		// Check for cancellation event
		if payload.EventType == EventOrderCancelled || strings.ToUpper(payload.Side) == "CANCEL" {
			found, removedOrder := c.registry.CancelOrder(payload.Asset, payload.OrderID)
			if found && removedOrder != nil {
				log.Printf("Order %s cancelled successfully from order book", payload.OrderID)
				_ = c.producer.PublishOrderCancelled(payload.OrderID, removedOrder.UserID, removedOrder.Asset)
			} else {
				log.Printf("Order %s not found in order book for cancellation", payload.OrderID)
			}
			continue
		}

		// Process normal order
		if payload.OrderID == "" || payload.Size <= 0 || payload.Price <= 0 {
			log.Printf("Invalid order payload discarded: %+v\n", payload)
			continue
		}

		side := orderbook.Buy
		if strings.ToUpper(payload.Side) == "SELL" {
			side = orderbook.Sell
		}

		order := &orderbook.Order{
			ID:        payload.OrderID,
			UserID:    payload.UserID,
			Asset:     payload.Asset,
			Size:      payload.Size,
			Price:     payload.Price,
			Side:      side,
			Timestamp: payload.Timestamp,
		}

		trades := c.registry.AddOrder(order)
		for _, trade := range trades {
			if err := c.producer.PublishTrade(trade); err != nil {
				log.Printf("Failed to publish trade: %v\n", err)
			}
		}
	}
}

func (c *EventConsumer) Close() {
	if err := c.reader.Close(); err != nil {
		log.Printf("failed to close reader: %v", err)
	}
}
