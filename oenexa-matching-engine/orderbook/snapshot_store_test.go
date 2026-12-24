package orderbook

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func TestOrderBookRegistrySnapshot_GivenRestingOrders_WhenSavedAndRestored_ThenPreservesStateAndDetectsCorruption(t *testing.T) {
	// Given
	reg := NewOrderBookRegistry("BTC-USDT")
	reg.AddOrder(&Order{ID: "bid-1", UserID: 1, Asset: "BTC-USDT", Size: 1.5, Price: 68000, Side: Buy, Timestamp: 1})
	reg.AddOrder(&Order{ID: "ask-1", UserID: 2, Asset: "ETH-USDT", Size: 4.0, Price: 3600, Side: Sell, Timestamp: 2})

	snapPath := filepath.Join(t.TempDir(), "orderbook_snapshot.json")

	// When: save & restore
	env, err := reg.SaveSnapshot(snapPath)
	if err != nil {
		t.Fatalf("SaveSnapshot failed: %v", err)
	}
	if len(env.Sha3Checksum) != 64 {
		t.Fatalf("Expected 64-char SHA3-256 checksum, got %d", len(env.Sha3Checksum))
	}

	restored, err := LoadRegistryFromSnapshot(snapPath)
	if err != nil {
		t.Fatalf("LoadRegistryFromSnapshot failed: %v", err)
	}

	// Then: restored order books match and execute crossing trades
	trades := restored.AddOrder(&Order{ID: "taker-1", UserID: 3, Asset: "BTC-USDT", Size: 1.0, Price: 68000, Side: Sell, Timestamp: 3})
	if len(trades) != 1 || trades[0].MakerOrderID != "bid-1" {
		t.Fatalf("Expected restored bid-1 to match, got %+v", trades)
	}

	// Tampered snapshot file must fail SHA3-256 integrity check
	raw, _ := os.ReadFile(snapPath)
	tampered := strings.Replace(string(raw), "68000", "99999", 1)
	_ = os.WriteFile(snapPath, []byte(tampered), 0o600)
	if _, err := LoadRegistryFromSnapshot(snapPath); err == nil {
		t.Fatal("Expected tampered snapshot to fail SHA3-256 verification")
	}
}
