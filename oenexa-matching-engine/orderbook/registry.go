package orderbook

import (
	"strings"
	"sync"
)

// OrderBookRegistry manages isolated, thread-safe OrderBook instances per trading pair
// so the matching engine dynamically routes orders across unlimited markets.
type OrderBookRegistry struct {
	mu           sync.RWMutex
	defaultPair  string
	books        map[string]*OrderBook
}

func NewOrderBookRegistry(defaultPair string) *OrderBookRegistry {
	clean := normalizePair(defaultPair)
	if clean == "" {
		clean = "BTC-USD"
	}
	reg := &OrderBookRegistry{
		defaultPair: clean,
		books:       make(map[string]*OrderBook),
	}
	reg.books[clean] = NewOrderBook(clean)
	return reg
}

func normalizePair(raw string) string {
	return strings.ToUpper(strings.TrimSpace(raw))
}

// GetOrCreate returns the OrderBook for pair, creating it lazily on first access.
func (r *OrderBookRegistry) GetOrCreate(pair string) *OrderBook {
	clean := normalizePair(pair)
	if clean == "" {
		clean = r.defaultPair
	}

	r.mu.RLock()
	if ob, ok := r.books[clean]; ok {
		r.mu.RUnlock()
		return ob
	}
	r.mu.RUnlock()

	r.mu.Lock()
	defer r.mu.Unlock()
	if ob, ok := r.books[clean]; ok {
		return ob
	}
	ob := NewOrderBook(clean)
	r.books[clean] = ob
	return ob
}

// AddOrder routes an incoming order to its symbol's order book.
func (r *OrderBookRegistry) AddOrder(order *Order) []Trade {
	return r.GetOrCreate(order.Asset).AddOrder(order)
}

// CancelOrder cancels an order in the specified pair (or searches all books when pair is empty).
func (r *OrderBookRegistry) CancelOrder(pair, orderID string) (bool, *Order) {
	clean := normalizePair(pair)
	if clean != "" {
		r.mu.RLock()
		ob, ok := r.books[clean]
		r.mu.RUnlock()
		if !ok {
			return false, nil
		}
		return ob.CancelOrder(orderID)
	}

	r.mu.RLock()
	books := make([]*OrderBook, 0, len(r.books))
	for _, ob := range r.books {
		books = append(books, ob)
	}
	r.mu.RUnlock()

	for _, ob := range books {
		if found, ord := ob.CancelOrder(orderID); found {
			return true, ord
		}
	}
	return false, nil
}

// Pairs returns all currently initialized trading pairs.
func (r *OrderBookRegistry) Pairs() []string {
	r.mu.RLock()
	defer r.mu.RUnlock()
	out := make([]string, 0, len(r.books))
	for pair := range r.books {
		out = append(out, pair)
	}
	return out
}
