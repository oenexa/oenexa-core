package orderbook

import (
	"sync"
	"testing"
)

func TestOrderBook_GivenRestingAsk_WhenTakerBuyCrossesSpread_ThenExecutesPartialFill(t *testing.T) {
	ob := NewOrderBook("BTC-USD")

	makerSell := &Order{
		ID:        "maker-sell-1",
		UserID:    1,
		Asset:     "BTC-USD",
		Size:      1.0,
		Price:     50000.0,
		Side:      Sell,
		Timestamp: 1000,
	}

	tradesInit := ob.AddOrder(makerSell)
	if len(tradesInit) != 0 {
		t.Fatalf("Expected 0 initial trades, got %d", len(tradesInit))
	}
	if len(ob.Asks) != 1 {
		t.Fatalf("Expected 1 resting order in Asks, got %d", len(ob.Asks))
	}

	takerBuy := &Order{
		ID:        "taker-buy-1",
		UserID:    2,
		Asset:     "BTC-USD",
		Size:      0.5,
		Price:     51000.0,
		Side:      Buy,
		Timestamp: 2000,
	}

	trades := ob.AddOrder(takerBuy)

	if len(trades) != 1 {
		t.Fatalf("Expected 1 trade executed, got %d", len(trades))
	}

	trade := trades[0]
	if trade.Price != 50000.0 {
		t.Errorf("Expected trade price 50000.0, got %f", trade.Price)
	}
	if trade.Size != 0.5 {
		t.Errorf("Expected trade size 0.5, got %f", trade.Size)
	}

	if len(ob.Asks) != 1 {
		t.Fatalf("Expected 1 remaining order in Asks, got %d", len(ob.Asks))
	}
	if ob.Asks[0].Size != 0.5 {
		t.Errorf("Expected remaining ask size 0.5, got %f", ob.Asks[0].Size)
	}
	if len(ob.Bids) != 0 {
		t.Fatalf("Expected 0 resting orders in Bids, got %d", len(ob.Bids))
	}
}

func TestOrderBook_GivenRestingBids_WhenTakerSellCrossesSpread_ThenExecutesFullAndPartialFills(t *testing.T) {
	ob := NewOrderBook("BTC-USD")

	makerBuy1 := &Order{
		ID:        "maker-buy-1",
		UserID:    10,
		Asset:     "BTC-USD",
		Size:      1.0,
		Price:     49000.0,
		Side:      Buy,
		Timestamp: 1000,
	}
	makerBuy2 := &Order{
		ID:        "maker-buy-2",
		UserID:    11,
		Asset:     "BTC-USD",
		Size:      1.0,
		Price:     50000.0,
		Side:      Buy,
		Timestamp: 1100,
	}

	ob.AddOrder(makerBuy1)
	ob.AddOrder(makerBuy2)

	if ob.Bids[0].Price != 50000.0 {
		t.Errorf("Expected highest bid first at 50000, got %f", ob.Bids[0].Price)
	}

	takerSell := &Order{
		ID:        "taker-sell-1",
		UserID:    12,
		Asset:     "BTC-USD",
		Size:      1.5,
		Price:     48000.0,
		Side:      Sell,
		Timestamp: 1200,
	}

	trades := ob.AddOrder(takerSell)

	if len(trades) != 2 {
		t.Fatalf("Expected 2 trades, got %d", len(trades))
	}

	if trades[0].Price != 50000.0 || trades[0].Size != 1.0 {
		t.Errorf("Unexpected trade 0: %+v", trades[0])
	}
	if trades[1].Price != 49000.0 || trades[1].Size != 0.5 {
		t.Errorf("Unexpected trade 1: %+v", trades[1])
	}

	if len(ob.Bids) != 1 {
		t.Fatalf("Expected 1 remaining bid, got %d", len(ob.Bids))
	}
	if ob.Bids[0].Size != 0.5 {
		t.Errorf("Expected remaining size 0.5, got %f", ob.Bids[0].Size)
	}
}

func TestOrderBook_GivenOrdersWithSamePrice_WhenAddedToBook_ThenEnforcesTimestampTieBreaking(t *testing.T) {
	ob := NewOrderBook("BTC-USD")

	bid1 := &Order{ID: "b1", UserID: 1, Price: 50000, Size: 1.0, Side: Buy, Timestamp: 2000}
	bid2 := &Order{ID: "b2", UserID: 2, Price: 50000, Size: 1.0, Side: Buy, Timestamp: 1000}

	ob.AddOrder(bid1)
	ob.AddOrder(bid2)

	if ob.Bids[0].ID != "b2" {
		t.Errorf("Expected b2 first in bids, got %s", ob.Bids[0].ID)
	}

	ask1 := &Order{ID: "a1", UserID: 3, Price: 51000, Size: 1.0, Side: Sell, Timestamp: 4000}
	ask2 := &Order{ID: "a2", UserID: 4, Price: 51000, Size: 1.0, Side: Sell, Timestamp: 3000}

	ob.AddOrder(ask1)
	ob.AddOrder(ask2)

	if ob.Asks[0].ID != "a2" {
		t.Errorf("Expected a2 first in asks, got %s", ob.Asks[0].ID)
	}

	ask3 := &Order{ID: "a3", UserID: 5, Price: 52000, Size: 1.0, Side: Sell, Timestamp: 5000}
	ob.AddOrder(ask3)

	if ob.Asks[len(ob.Asks)-1].ID != "a3" {
		t.Errorf("Expected a3 last in asks, got %s", ob.Asks[len(ob.Asks)-1].ID)
	}
}

func TestOrderBook_GivenOrderCancellation_WhenOrderExists_ThenRemovesSuccessfully(t *testing.T) {
	ob := NewOrderBook("BTC-USD")

	bid := &Order{ID: "bid-cancel-1", UserID: 10, Price: 49500, Size: 2.0, Side: Buy, Timestamp: 1000}
	ask := &Order{ID: "ask-cancel-1", UserID: 11, Price: 50500, Size: 1.5, Side: Sell, Timestamp: 1001}

	ob.AddOrder(bid)
	ob.AddOrder(ask)

	// Cancel existing bid
	found, removedOrder := ob.CancelOrder("bid-cancel-1")
	if !found || removedOrder == nil {
		t.Fatalf("Expected successful bid cancellation")
	}
	if removedOrder.ID != "bid-cancel-1" || removedOrder.Size != 2.0 {
		t.Errorf("Unexpected removed order: %+v", removedOrder)
	}
	if len(ob.Bids) != 0 {
		t.Errorf("Expected 0 bids after cancellation, got %d", len(ob.Bids))
	}

	// Cancel existing ask
	foundAsk, removedAsk := ob.CancelOrder("ask-cancel-1")
	if !foundAsk || removedAsk == nil {
		t.Fatalf("Expected successful ask cancellation")
	}
	if removedAsk.ID != "ask-cancel-1" {
		t.Errorf("Unexpected removed ask: %+v", removedAsk)
	}
	if len(ob.Asks) != 0 {
		t.Errorf("Expected 0 asks after cancellation, got %d", len(ob.Asks))
	}

	// Cancel non-existent order
	foundNonExistent, _ := ob.CancelOrder("random-order-999")
	if foundNonExistent {
		t.Errorf("Expected false when cancelling non-existent order")
	}
}

func TestOrderBook_GivenSelfTrade_WhenSameUserIDCrosses_ThenPreventsSelfCrossing(t *testing.T) {
	ob := NewOrderBook("BTC-USD")

	// Maker sell by User 100
	ob.AddOrder(&Order{
		ID:        "maker-sell-100",
		UserID:    100,
		Asset:     "BTC-USD",
		Size:      1.0,
		Price:     50000.0,
		Side:      Sell,
		Timestamp: 1000,
	})

	// Taker buy ALSO by User 100 (attempted wash trade)
	trades := ob.AddOrder(&Order{
		ID:        "taker-buy-100",
		UserID:    100,
		Asset:     "BTC-USD",
		Size:      1.0,
		Price:     50000.0,
		Side:      Buy,
		Timestamp: 2000,
	})

	// STP prevents matching against same user ID
	if len(trades) != 0 {
		t.Fatalf("Expected 0 trades due to Self-Trade Prevention, got %d", len(trades))
	}

	// The maker ask remains in the book and the taker buy rests in Bids
	if len(ob.Asks) != 1 || ob.Asks[0].ID != "maker-sell-100" {
		t.Errorf("Expected maker ask to remain in order book")
	}
	if len(ob.Bids) != 1 || ob.Bids[0].ID != "taker-buy-100" {
		t.Errorf("Expected taker buy to rest in Bids")
	}
}

func TestOrderBook_GivenMultipleOrders_WhenGetSnapshotCalled_ThenAggregatesDepthLevels(t *testing.T) {
	ob := NewOrderBook("BTC-USD")

	ob.AddOrder(&Order{ID: "b1", UserID: 1, Price: 50000, Size: 1.0, Side: Buy, Timestamp: 1000})
	ob.AddOrder(&Order{ID: "b2", UserID: 2, Price: 50000, Size: 2.5, Side: Buy, Timestamp: 1010})
	ob.AddOrder(&Order{ID: "b3", UserID: 3, Price: 49900, Size: 0.5, Side: Buy, Timestamp: 1020})

	ob.AddOrder(&Order{ID: "a1", UserID: 4, Price: 50100, Size: 1.2, Side: Sell, Timestamp: 1030})
	ob.AddOrder(&Order{ID: "a2", UserID: 5, Price: 50200, Size: 3.0, Side: Sell, Timestamp: 1040})

	snapshot := ob.GetSnapshot(10)

	if snapshot.Pair != "BTC-USD" {
		t.Errorf("Expected pair BTC-USD, got %s", snapshot.Pair)
	}
	if len(snapshot.Bids) != 2 {
		t.Fatalf("Expected 2 aggregated bid levels, got %d", len(snapshot.Bids))
	}
	if snapshot.Bids[0].Price != 50000 || snapshot.Bids[0].Size != 3.5 || snapshot.Bids[0].Count != 2 {
		t.Errorf("Unexpected top bid level: %+v", snapshot.Bids[0])
	}
	if snapshot.Bids[1].Price != 49900 || snapshot.Bids[1].Size != 0.5 {
		t.Errorf("Unexpected second bid level: %+v", snapshot.Bids[1])
	}

	if len(snapshot.Asks) != 2 {
		t.Fatalf("Expected 2 ask levels, got %d", len(snapshot.Asks))
	}
	if snapshot.Asks[0].Price != 50100 || snapshot.Asks[0].Size != 1.2 {
		t.Errorf("Unexpected top ask level: %+v", snapshot.Asks[0])
	}
}

func TestOrderBook_GivenConcurrentAccess_WhenMutatedConcurrently_ThenThreadSafeWithoutDataRaces(t *testing.T) {
	ob := NewOrderBook("BTC-USD")
	var wg sync.WaitGroup

	numRoutines := 50
	wg.Add(numRoutines * 3)

	// Concurrently add bids
	for i := 0; i < numRoutines; i++ {
		go func(idx int) {
			defer wg.Done()
			ob.AddOrder(&Order{
				ID:        "b-conc-" + string(rune(idx)),
				UserID:    int64(idx + 100),
				Price:     40000 + float64(idx%10),
				Size:      0.1,
				Side:      Buy,
				Timestamp: int64(1000 + idx),
			})
		}(i)
	}

	// Concurrently query snapshots and orders
	for i := 0; i < numRoutines; i++ {
		go func() {
			defer wg.Done()
			_ = ob.GetSnapshot(5)
			_ = ob.GetOrder("non-existent")
		}()
	}

	// Concurrently add asks and cancel some
	for i := 0; i < numRoutines; i++ {
		go func(idx int) {
			defer wg.Done()
			orderID := "a-conc-" + string(rune(idx))
			ob.AddOrder(&Order{
				ID:        orderID,
				UserID:    int64(idx + 500),
				Price:     60000 + float64(idx%10),
				Size:      0.2,
				Side:      Sell,
				Timestamp: int64(2000 + idx),
			})
			if idx%2 == 0 {
				ob.CancelOrder(orderID)
			}
		}(i)
	}

	wg.Wait()
}
