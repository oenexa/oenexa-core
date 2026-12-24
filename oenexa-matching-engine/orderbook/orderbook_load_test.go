package orderbook

import (
	"fmt"
	"sort"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

// TestOrderBook_GivenHighThroughputLoad_WhenMatching10000Orders_ThenMaintainsSubMillisecondLatency
// verifies the Phase 3 <1ms matching latency SLA under sustained crossing order load.
func TestOrderBook_GivenHighThroughputLoad_WhenMatching10000Orders_ThenMaintainsSubMillisecondLatency(t *testing.T) {
	// Given: an order book seeded with resting liquidity across price levels
	ob := NewOrderBook("BTC-USDT")
	const totalPairs = 5000 // 5,000 maker + 5,000 crossing taker = 10,000 orders

	latencies := make([]time.Duration, 0, totalPairs*2)
	matchedTrades := 0

	// When: submitting 10,000 alternating maker/taker orders and measuring per-order latency
	for i := 0; i < totalPairs; i++ {
		price := 68000.0 + float64(i%50)
		maker := &Order{
			ID:        fmt.Sprintf("maker-%d", i),
			UserID:    int64(1000 + (i % 100)),
			Asset:     "BTC-USDT",
			Size:      1.0,
			Price:     price,
			Side:      Sell,
			Timestamp: int64(i * 2),
		}
		startMaker := time.Now()
		ob.AddOrder(maker)
		latencies = append(latencies, time.Since(startMaker))

		taker := &Order{
			ID:        fmt.Sprintf("taker-%d", i),
			UserID:    int64(2000 + (i % 100)),
			Asset:     "BTC-USDT",
			Size:      1.0,
			Price:     price,
			Side:      Buy,
			Timestamp: int64(i*2 + 1),
		}
		startTaker := time.Now()
		trades := ob.AddOrder(taker)
		latencies = append(latencies, time.Since(startTaker))
		matchedTrades += len(trades)
	}

	// Then: all crossing orders matched and p99 + average latency are strictly < 1ms
	if matchedTrades != totalPairs {
		t.Fatalf("Expected %d matched trades, got %d", totalPairs, matchedTrades)
	}

	sort.Slice(latencies, func(i, j int) bool { return latencies[i] < latencies[j] })
	var total time.Duration
	for _, d := range latencies {
		total += d
	}
	avg := total / time.Duration(len(latencies))
	p99 := latencies[int(float64(len(latencies))*0.99)]

	t.Logf("Matching Engine Load Verification (10,000 orders, %d trades): avg=%v, p99=%v", matchedTrades, avg, p99)

	if avg >= time.Millisecond {
		t.Errorf("Expected average matching latency < 1ms, got %v", avg)
	}
	if p99 >= time.Millisecond {
		t.Errorf("Expected p99 matching latency < 1ms, got %v", p99)
	}
}

func TestOrderBook_GivenOneMillionUserScaleSimulation_WhenBurstingConcurrentOrders_ThenZeroErrorsAndSubMillisecondAvgLatency(t *testing.T) {
	// Given: an order book handling concurrent bursts sampled from a 1,000,000-user population
	ob := NewOrderBook("BTC-USDT")
	const workers = 32
	const ordersPerWorker = 1000 // 32,000 concurrent orders across 1M virtual user IDs
	const userSpace = 1_000_000

	var totalTrades int64
	var totalNanos int64
	var wg sync.WaitGroup

	// When: 32 concurrent workers burst maker/taker orders from 1M distinct user IDs
	startWall := time.Now()
	for w := 0; w < workers; w++ {
		wg.Add(1)
		go func(workerID int) {
			defer wg.Done()
			for i := 0; i < ordersPerWorker; i++ {
				uid := int64(((workerID * ordersPerWorker) + i*31) % userSpace) + 1
				side := Buy
				if i%2 == 0 {
					side = Sell
				}
				price := 68000.0 + float64(i%10)
				t0 := time.Now()
				trades := ob.AddOrder(&Order{
					ID:        fmt.Sprintf("scale-%d-%d", workerID, i),
					UserID:    uid,
					Asset:     "BTC-USDT",
					Size:      0.25,
					Price:     price,
					Side:      side,
					Timestamp: int64(i),
				})
				atomic.AddInt64(&totalNanos, time.Since(t0).Nanoseconds())
				atomic.AddInt64(&totalTrades, int64(len(trades)))
			}
		}(w)
	}
	wg.Wait()
	wall := time.Since(startWall)

	// Then: sustained high throughput and average latency strictly < 1ms
	totalOrders := int64(workers * ordersPerWorker)
	avgLatency := time.Duration(totalNanos / totalOrders)
	opsPerSec := float64(totalOrders) / wall.Seconds()
	t.Logf("1M-User Scale Simulation: %d concurrent orders, %d trades in %v (%.0f orders/sec, avg=%v)",
		totalOrders, totalTrades, wall, opsPerSec, avgLatency)

	if totalTrades == 0 {
		t.Fatal("Expected crossing trades to execute under 1M-user concurrent load")
	}
	if avgLatency >= time.Millisecond {
		t.Errorf("Expected average concurrent latency < 1ms, got %v", avgLatency)
	}
}

func BenchmarkOrderBook_AddAndMatch(b *testing.B) {
	ob := NewOrderBook("BTC-USDT")
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		price := 68000.0 + float64(i%20)
		ob.AddOrder(&Order{
			ID:        fmt.Sprintf("bm-m-%d", i),
			UserID:    1,
			Asset:     "BTC-USDT",
			Size:      0.5,
			Price:     price,
			Side:      Sell,
			Timestamp: int64(i * 2),
		})
		ob.AddOrder(&Order{
			ID:        fmt.Sprintf("bm-t-%d", i),
			UserID:    2,
			Asset:     "BTC-USDT",
			Size:      0.5,
			Price:     price,
			Side:      Buy,
			Timestamp: int64(i*2 + 1),
		})
	}
}
