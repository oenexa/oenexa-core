package orderbook

import (
	"fmt"
	"os"
	"sort"
	"strings"
	"sync"
	"time"
)

var verboseTradeLog = strings.EqualFold(strings.TrimSpace(os.Getenv("ORDERBOOK_VERBOSE_LOG")), "true")

type Side int

const (
	Buy Side = iota
	Sell
)

func (s Side) String() string {
	switch s {
	case Buy:
		return "BUY"
	case Sell:
		return "SELL"
	default:
		return "UNKNOWN"
	}
}

type Order struct {
	ID        string  `json:"id"`
	UserID    int64   `json:"userId"`
	Asset     string  `json:"asset"`
	Size      float64 `json:"size"`
	Price     float64 `json:"price"`
	Side      Side    `json:"side"`
	Timestamp int64   `json:"timestamp"`
}

type Trade struct {
	MakerOrderID string  `json:"makerOrderId"`
	TakerOrderID string  `json:"takerOrderId"`
	MakerUserID  int64   `json:"makerUserId"`
	TakerUserID  int64   `json:"takerUserId"`
	Price        float64 `json:"price"`
	Size         float64 `json:"size"`
	Timestamp    int64   `json:"timestamp"`
}

type PriceLevel struct {
	Price float64 `json:"price"`
	Size  float64 `json:"size"`
	Count int     `json:"count"`
}

type OrderBookSnapshot struct {
	Pair      string       `json:"pair"`
	Timestamp int64        `json:"timestamp"`
	Bids      []PriceLevel `json:"bids"`
	Asks      []PriceLevel `json:"asks"`
}

type OrderBook struct {
	Pair  string
	Bids  []*Order // Sorted descending by price, then ascending by time
	Asks  []*Order // Sorted ascending by price, then ascending by time
	mutex sync.RWMutex
}

func NewOrderBook(pair string) *OrderBook {
	return &OrderBook{
		Pair: pair,
		Bids: make([]*Order, 0),
		Asks: make([]*Order, 0),
	}
}

// AddOrder processes an incoming taker order against the resting maker book.
// It executes matching trades and rests any unfilled remainder in the appropriate book side.
func (ob *OrderBook) AddOrder(order *Order) []Trade {
	ob.mutex.Lock()
	defer ob.mutex.Unlock()

	var trades []Trade

	if order.Side == Buy {
		trades = ob.match(order, &ob.Asks, true)
		if order.Size > 0 {
			ob.Bids = append(ob.Bids, order)
			sort.Slice(ob.Bids, func(i, j int) bool {
				if ob.Bids[i].Price == ob.Bids[j].Price {
					return ob.Bids[i].Timestamp < ob.Bids[j].Timestamp
				}
				return ob.Bids[i].Price > ob.Bids[j].Price // Descending
			})
		}
	} else {
		trades = ob.match(order, &ob.Bids, false)
		if order.Size > 0 {
			ob.Asks = append(ob.Asks, order)
			sort.Slice(ob.Asks, func(i, j int) bool {
				if ob.Asks[i].Price == ob.Asks[j].Price {
					return ob.Asks[i].Timestamp < ob.Asks[j].Timestamp
				}
				return ob.Asks[i].Price < ob.Asks[j].Price // Ascending
			})
		}
	}

	if verboseTradeLog {
		for _, t := range trades {
			fmt.Printf("Trade Executed: Maker %s vs Taker %s at price %f for size %f\n", t.MakerOrderID, t.TakerOrderID, t.Price, t.Size)
		}
	}

	return trades
}

// CancelOrder removes a resting order by ID from either Bids or Asks.
// Returns true and the removed order if found, or false and nil if not found.
func (ob *OrderBook) CancelOrder(orderID string) (bool, *Order) {
	ob.mutex.Lock()
	defer ob.mutex.Unlock()

	// Check bids
	for i, order := range ob.Bids {
		if order.ID == orderID {
			ob.Bids = append(ob.Bids[:i], ob.Bids[i+1:]...)
			return true, order
		}
	}

	// Check asks
	for i, order := range ob.Asks {
		if order.ID == orderID {
			ob.Asks = append(ob.Asks[:i], ob.Asks[i+1:]...)
			return true, order
		}
	}

	return false, nil
}

// GetOrder looks up an order by ID in the order book.
func (ob *OrderBook) GetOrder(orderID string) *Order {
	ob.mutex.RLock()
	defer ob.mutex.RUnlock()

	for _, o := range ob.Bids {
		if o.ID == orderID {
			return o
		}
	}
	for _, o := range ob.Asks {
		if o.ID == orderID {
			return o
		}
	}
	return nil
}

// GetSnapshot aggregates the top N price levels for bids and asks.
func (ob *OrderBook) GetSnapshot(depth int) *OrderBookSnapshot {
	ob.mutex.RLock()
	defer ob.mutex.RUnlock()

	if depth <= 0 {
		depth = 20
	}

	bids := aggregateLevels(ob.Bids, depth)
	asks := aggregateLevels(ob.Asks, depth)

	return &OrderBookSnapshot{
		Pair:      ob.Pair,
		Timestamp: time.Now().UnixMilli(),
		Bids:      bids,
		Asks:      asks,
	}
}

func aggregateLevels(orders []*Order, maxDepth int) []PriceLevel {
	levels := make([]PriceLevel, 0)
	levelMap := make(map[float64]*PriceLevel)

	for _, o := range orders {
		lvl, exists := levelMap[o.Price]
		if !exists {
			if len(levels) >= maxDepth {
				continue
			}
			newLevel := PriceLevel{
				Price: o.Price,
				Size:  o.Size,
				Count: 1,
			}
			levels = append(levels, newLevel)
			levelMap[o.Price] = &levels[len(levels)-1]
		} else {
			lvl.Size += o.Size
			lvl.Count++
		}
	}

	return levels
}

func (ob *OrderBook) match(taker *Order, book *[]*Order, isBuy bool) []Trade {
	var trades []Trade
	b := *book

	for i := 0; i < len(b) && taker.Size > 0; i++ {
		maker := b[i]

		// Check if prices cross
		if isBuy && taker.Price < maker.Price {
			break
		}
		if !isBuy && taker.Price > maker.Price {
			break
		}

		// Self-trade prevention (STP): Prevent matching against orders from the same user
		if maker.UserID == taker.UserID {
			continue
		}

		// Calculate trade size
		tradeSize := taker.Size
		if maker.Size < taker.Size {
			tradeSize = maker.Size
		}

		// Execute trade
		trade := Trade{
			MakerOrderID: maker.ID,
			TakerOrderID: taker.ID,
			MakerUserID:  maker.UserID,
			TakerUserID:  taker.UserID,
			Price:        maker.Price, // Maker price always wins
			Size:         tradeSize,
			Timestamp:    time.Now().UnixMilli(),
		}
		trades = append(trades, trade)

		// Update sizes
		taker.Size -= tradeSize
		maker.Size -= tradeSize
	}

	// Remove fully filled orders from the book (in-place filtering)
	n := 0
	for _, order := range b {
		if order.Size > 0 {
			b[n] = order
			n++
		}
	}
	*book = b[:n]

	return trades
}
