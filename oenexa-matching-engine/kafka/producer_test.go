package kafka

import (
	"context"
	"errors"
	"testing"

	"github.com/oenexa/matching-engine/orderbook"
	"github.com/segmentio/kafka-go"
)

type TestMessageWriter struct {
	writeErr error
	closeErr error
	messages []kafka.Message
}

func (m *TestMessageWriter) WriteMessages(ctx context.Context, msgs ...kafka.Message) error {
	if m.writeErr != nil {
		return m.writeErr
	}
	m.messages = append(m.messages, msgs...)
	return nil
}

func (m *TestMessageWriter) Close() error {
	return m.closeErr
}

func TestTradeProducer_GivenValidTrade_WhenPublished_ThenWritesToKafka(t *testing.T) {
	writer := &TestMessageWriter{}
	producer := NewTradeProducerWithWriter(writer)
	defer producer.Close()

	trade := orderbook.Trade{
		MakerOrderID: "maker-1",
		TakerOrderID: "taker-1",
		MakerUserID:  10,
		TakerUserID:  20,
		Price:        50000.0,
		Size:         1.5,
		Timestamp:    1700000000000,
	}

	err := producer.PublishTrade(trade)
	if err != nil {
		t.Fatalf("Expected nil error, got %v", err)
	}

	if len(writer.messages) != 1 {
		t.Fatalf("Expected 1 message, got %d", len(writer.messages))
	}
	if string(writer.messages[0].Key) != "maker-1" {
		t.Errorf("Expected partition key 'maker-1', got '%s'", string(writer.messages[0].Key))
	}
}

func TestTradeProducer_GivenOrderCancelled_WhenPublished_ThenWritesCancelledEvent(t *testing.T) {
	writer := &TestMessageWriter{}
	producer := NewTradeProducerWithWriter(writer)
	defer producer.Close()

	err := producer.PublishOrderCancelled("cancel-ord-1", 100, "BTC-USD")
	if err != nil {
		t.Fatalf("Expected nil error, got %v", err)
	}

	if len(writer.messages) != 1 {
		t.Fatalf("Expected 1 message, got %d", len(writer.messages))
	}
	if string(writer.messages[0].Key) != "cancel-ord-1" {
		t.Errorf("Expected partition key 'cancel-ord-1', got '%s'", string(writer.messages[0].Key))
	}
}

func TestTradeProducer_GivenWriterError_WhenPublished_ThenReturnsError(t *testing.T) {
	writer := &TestMessageWriter{writeErr: errors.New("connection refused")}
	producer := NewTradeProducerWithWriter(writer)

	err := producer.PublishTrade(orderbook.Trade{
		MakerOrderID: "maker-fail",
		Price:        1000,
		Size:         1,
	})

	if err == nil {
		t.Fatalf("Expected error from failing writer, got nil")
	}
}
