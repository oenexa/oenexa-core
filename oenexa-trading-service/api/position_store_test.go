package api

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func TestFilePositionStore_GivenMarginAndFuturesPositions_WhenSavedAndReloaded_ThenRestoresStateAndRejectsTampering(t *testing.T) {
	// Given
	dir := t.TempDir()
	marginFile := filepath.Join(dir, "margin.json")
	futuresFile := filepath.Join(dir, "futures.json")
	store := NewFilePositionStore(marginFile, futuresFile)

	marginEngine := NewMarginEngine(LoadMarginConfig())
	mPos, err := marginEngine.OpenPosition(OpenMarginPositionRequest{
		UserID: 101, Asset: "BTC-USDT", Side: "LONG", Size: 1.0, EntryPrice: 68000, Leverage: 5,
	})
	if err != nil {
		t.Fatalf("OpenPosition margin failed: %v", err)
	}

	futuresEngine := NewFuturesEngine(LoadFuturesConfig())
	fPos, err := futuresEngine.OpenPosition(OpenFuturesPositionRequest{
		UserID: 202, Contract: "ETH-USDT-PERP", Side: "SHORT", Quantity: 5.0, EntryPrice: 3500, Leverage: 10,
	})
	if err != nil {
		t.Fatalf("OpenPosition futures failed: %v", err)
	}

	// When: persist & reload
	if err := store.SaveMarginPositions(marginEngine.ListPositions(0)); err != nil {
		t.Fatalf("SaveMarginPositions failed: %v", err)
	}
	if err := store.SaveFuturesPositions(futuresEngine.ListPositions(0)); err != nil {
		t.Fatalf("SaveFuturesPositions failed: %v", err)
	}

	loadedM, err := store.LoadMarginPositions()
	if err != nil || len(loadedM) != 1 || loadedM[0].PositionID != mPos.PositionID {
		t.Fatalf("Expected 1 restored margin position, got err=%v len=%d", err, len(loadedM))
	}
	loadedF, err := store.LoadFuturesPositions()
	if err != nil || len(loadedF) != 1 || loadedF[0].PositionID != fPos.PositionID {
		t.Fatalf("Expected 1 restored futures position, got err=%v len=%d", err, len(loadedF))
	}

	// Tampered file fails SHA3-256 verification
	raw, _ := os.ReadFile(marginFile)
	_ = os.WriteFile(marginFile, []byte(strings.Replace(string(raw), "68000", "99999", 1)), 0o600)
	if _, err := store.LoadMarginPositions(); err == nil {
		t.Fatal("Expected tampered margin store file to fail SHA3-256 verification")
	}
}
