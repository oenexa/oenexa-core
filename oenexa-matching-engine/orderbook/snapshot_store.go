package orderbook

import (
	"crypto/sha3"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"time"
)

// PersistedBookState captures resting maker orders for a single pair.
type PersistedBookState struct {
	Pair string   `json:"pair"`
	Bids []*Order `json:"bids"`
	Asks []*Order `json:"asks"`
}

// RegistrySnapshotEnvelope stores all order books with a quantum-safe SHA3-256 checksum.
type RegistrySnapshotEnvelope struct {
	Version      string               `json:"version"`
	DefaultPair  string               `json:"defaultPair"`
	CapturedAtMs int64                `json:"capturedAtMs"`
	Books        []PersistedBookState `json:"books"`
	Sha3Checksum string               `json:"sha3Checksum"`
}

func computeSnapshotChecksum(defaultPair string, capturedAtMs int64, books []PersistedBookState) (string, error) {
	payload, err := json.Marshal(struct {
		DefaultPair  string               `json:"defaultPair"`
		CapturedAtMs int64                `json:"capturedAtMs"`
		Books        []PersistedBookState `json:"books"`
	}{
		DefaultPair:  defaultPair,
		CapturedAtMs: capturedAtMs,
		Books:        books,
	})
	if err != nil {
		return "", err
	}
	sum := sha3.Sum256(payload)
	return hex.EncodeToString(sum[:]), nil
}

// SaveSnapshot writes an atomic, SHA3-256-verified snapshot of all resting order books to filePath.
func (r *OrderBookRegistry) SaveSnapshot(filePath string) (*RegistrySnapshotEnvelope, error) {
	if filePath == "" {
		return nil, errors.New("snapshot filePath is required")
	}

	r.mu.RLock()
	books := make([]PersistedBookState, 0, len(r.books))
	for pair, ob := range r.books {
		ob.mutex.RLock()
		bids := make([]*Order, len(ob.Bids))
		for i, o := range ob.Bids {
			cp := *o
			bids[i] = &cp
		}
		asks := make([]*Order, len(ob.Asks))
		for i, o := range ob.Asks {
			cp := *o
			asks[i] = &cp
		}
		ob.mutex.RUnlock()
		books = append(books, PersistedBookState{Pair: pair, Bids: bids, Asks: asks})
	}
	defaultPair := r.defaultPair
	r.mu.RUnlock()

	nowMs := time.Now().UnixMilli()
	checksum, err := computeSnapshotChecksum(defaultPair, nowMs, books)
	if err != nil {
		return nil, fmt.Errorf("compute snapshot checksum: %w", err)
	}

	env := &RegistrySnapshotEnvelope{
		Version:      "v1",
		DefaultPair:  defaultPair,
		CapturedAtMs: nowMs,
		Books:        books,
		Sha3Checksum: checksum,
	}
	raw, err := json.MarshalIndent(env, "", "  ")
	if err != nil {
		return nil, fmt.Errorf("marshal snapshot: %w", err)
	}
	tmpPath := filePath + ".tmp"
	if err := os.WriteFile(tmpPath, raw, 0o600); err != nil {
		return nil, fmt.Errorf("write snapshot temp file: %w", err)
	}
	if err := os.Rename(tmpPath, filePath); err != nil {
		return nil, fmt.Errorf("atomic rename snapshot: %w", err)
	}
	return env, nil
}

// LoadRegistryFromSnapshot verifies the SHA3-256 checksum and restores all resting order books.
func LoadRegistryFromSnapshot(filePath string) (*OrderBookRegistry, error) {
	cleanPath := filepath.Clean(filePath)
	root, err := os.OpenRoot(filepath.Dir(cleanPath))
	if err != nil {
		return nil, fmt.Errorf("open snapshot root: %w", err)
	}
	defer root.Close()

	f, err := root.Open(filepath.Base(cleanPath))
	if err != nil {
		return nil, fmt.Errorf("open snapshot: %w", err)
	}
	defer f.Close()

	raw, err := io.ReadAll(f)
	if err != nil {
		return nil, fmt.Errorf("read snapshot: %w", err)
	}
	var env RegistrySnapshotEnvelope
	if err := json.Unmarshal(raw, &env); err != nil {
		return nil, fmt.Errorf("unmarshal snapshot: %w", err)
	}
	expected, err := computeSnapshotChecksum(env.DefaultPair, env.CapturedAtMs, env.Books)
	if err != nil {
		return nil, err
	}
	if subtle.ConstantTimeCompare([]byte(expected), []byte(env.Sha3Checksum)) != 1 {
		return nil, errors.New("orderbook snapshot SHA3-256 integrity verification failed")
	}

	reg := NewOrderBookRegistry(env.DefaultPair)
	reg.mu.Lock()
	defer reg.mu.Unlock()
	for _, b := range env.Books {
		ob := NewOrderBook(b.Pair)
		ob.Bids = append(ob.Bids, b.Bids...)
		ob.Asks = append(ob.Asks, b.Asks...)
		reg.books[b.Pair] = ob
	}
	return reg, nil
}
