package kafka

import (
	"context"
	"encoding/json"
	"fmt"
	"log"

	"github.com/oenexa/matching-engine/orderbook"
	"github.com/segmentio/kafka-go"
)

type MessageWriter interface {
	WriteMessages(ctx context.Context, msgs ...kafka.Message) error
	Close() error
}

type TradeProducer struct {
	writer MessageWriter
}

func NewTradeProducerWithWriter(writer MessageWriter) *TradeProducer {
	return &TradeProducer{writer: writer}
}

func NewTradeProducer(brokers []string, topic string) *TradeProducer {
	w := &kafka.Writer{
		Addr:     kafka.TCP(brokers...),
		Topic:    topic,
		Balancer: &kafka.LeastBytes{},
	}
	return &TradeProducer{writer: w}
}

func (p *TradeProducer) PublishTrade(trade orderbook.Trade) error {
	tradeMap := map[string]interface{}{
		"makerOrderId": trade.MakerOrderID,
		"takerOrderId": trade.TakerOrderID,
		"makerUserId":  trade.MakerUserID,
		"takerUserId":  trade.TakerUserID,
		"price":        trade.Price,
		"size":         trade.Size,
		"timestamp":    trade.Timestamp,
	}

	payloadBytes, err := json.Marshal(tradeMap)
	if err != nil {
		return fmt.Errorf("failed to marshal trade: %w", err)
	}

	msg := kafka.Message{
		Key:   []byte(trade.MakerOrderID),
		Value: payloadBytes,
	}

	err = p.writer.WriteMessages(context.Background(), msg)
	if err != nil {
		log.Printf("Failed to produce trade: %v\n", err)
		return err
	}

	log.Printf("Published trade execution to Kafka: %s\n", string(payloadBytes))
	return nil
}

func (p *TradeProducer) PublishOrderCancelled(orderID string, userID int64, asset string) error {
	event := map[string]interface{}{
		"eventType": "ORDER_CANCELLED",
		"orderId":   orderID,
		"userId":    userID,
		"asset":     asset,
	}

	payloadBytes, err := json.Marshal(event)
	if err != nil {
		return fmt.Errorf("failed to marshal order cancelled event: %w", err)
	}

	msg := kafka.Message{
		Key:   []byte(orderID),
		Value: payloadBytes,
	}

	return p.writer.WriteMessages(context.Background(), msg)
}

func (p *TradeProducer) Close() {
	if p.writer != nil {
		if err := p.writer.Close(); err != nil {
			log.Printf("failed to close writer: %v", err)
		}
	}
}
