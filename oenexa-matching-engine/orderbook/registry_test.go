package orderbook

import (
	"sync"
	"testing"
)

func TestOrderBookRegistry_GivenMultipleTradingPairs_WhenOrdersAddedAndCancelled_ThenIsolatesBooksConcurrently(t *testing.T) {
	// Given
	reg := NewOrderBookRegistry("BTC-USDT")
	pairs := []string{"BTC-USDT", "ETH-USDT", "SOL-USDT", "ONXC-USDT"}

	// When: concurrent makers & takers across 4 distinct pairs
	var wg sync.WaitGroup
	for _, pair := range pairs {
		p := pair
		wg.Add(1)
		go func() {
			defer wg.Done()
			reg.AddOrder(&Order{ID: "m-" + p, UserID: 1, Asset: p, Size: 2.0, Price: 100.0, Side: Sell, Timestamp: 1})
			trades := reg.AddOrder(&Order{ID: "t-" + p, UserID: 2, Asset: p, Size: 1.0, Price: 100.0, Side: Buy, Timestamp: 2})
			if len(trades) != 1 {
				t.Errorf("Expected 1 trade for %s, got %d", p, len(trades))
			}
		}()
	}
	wg.Wait()

	// Then: 4 isolated order books exist and remaining resting maker orders can be cancelled
	if len(reg.Pairs()) != 4 {
		t.Fatalf("Expected 4 pairs, got %d", len(reg.Pairs()))
	}
	found, removed := reg.CancelOrder("ETH-USDT", "m-ETH-USDT")
	if !found || removed == nil || removed.Size != 1.0 {
		t.Fatalf("Expected remaining ETH-USDT maker order (size 1.0) to cancel, got found=%v removed=%+v", found, removed)
	}
	// Cancel without specifying pair searches all books
	foundAny, _ := reg.CancelOrder("", "m-SOL-USDT")
	if !foundAny {
		t.Fatal("Expected wildcard pair cancel to locate m-SOL-USDT")
	}
}
