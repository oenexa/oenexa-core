package kafka

import (
	"context"
	"errors"
	"strings"
	"testing"

	kafkago "github.com/segmentio/kafka-go"
)

type stubCancelWriter struct {
	messages []kafkago.Message
	writeErr error
	closeErr error
}

func (s *stubCancelWriter) WriteMessages(_ context.Context, msgs ...kafkago.Message) error {
	if s.writeErr != nil {
		return s.writeErr
	}
	s.messages = append(s.messages, msgs...)
	return nil
}

func (s *stubCancelWriter) Close() error {
	return s.closeErr
}

func TestPublishOrderCancelled_SuccessAndError(t *testing.T) {
	w := &stubCancelWriter{}
	p := NewEventProducerWithWriter(w)

	if err := p.PublishOrderCancelled("ord-cancel-1", 42, "BTC-USDT"); err != nil {
		t.Fatalf("expected nil error, got %v", err)
	}
	if len(w.messages) != 1 {
		t.Fatalf("expected 1 message, got %d", len(w.messages))
	}
	if string(w.messages[0].Key) != "ord-cancel-1" {
		t.Fatalf("unexpected key: %s", string(w.messages[0].Key))
	}
	if !strings.Contains(string(w.messages[0].Value), `"ORDER_CANCELLED"`) {
		t.Fatalf("expected ORDER_CANCELLED in payload: %s", string(w.messages[0].Value))
	}

	// Error branch
	wErr := &stubCancelWriter{writeErr: errors.New("broker unavailable")}
	pErr := NewEventProducerWithWriter(wErr)
	if err := pErr.PublishOrderCancelled("ord-cancel-2", 42, "ETH-USDT"); err == nil {
		t.Fatal("expected error when writer fails")
	}

	// Close error branch
	wCloseErr := &stubCancelWriter{closeErr: errors.New("close failed")}
	pCloseErr := NewEventProducerWithWriter(wCloseErr)
	if err := pCloseErr.Close(); err == nil {
		t.Fatal("expected close error")
	}
}
