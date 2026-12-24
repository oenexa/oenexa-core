package api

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
	"sync"
)

// PositionStore abstracts durable persistence for Margin and Futures positions
// (allowing atomic file, Redis, or PostgreSQL backends for restart resilience).
type PositionStore interface {
	SaveMarginPositions(positions []MarginPosition) error
	LoadMarginPositions() ([]MarginPosition, error)
	SaveFuturesPositions(positions []FuturesPosition) error
	LoadFuturesPositions() ([]FuturesPosition, error)
}

type signedPositionBundle[T any] struct {
	Items        []T    `json:"items"`
	Sha3Checksum string `json:"sha3Checksum"`
}

// FilePositionStore provides an atomic, SHA3-256-verified JSON persistence backend.
type FilePositionStore struct {
	mu          sync.Mutex
	marginPath  string
	futuresPath string
}

func NewFilePositionStore(marginPath, futuresPath string) *FilePositionStore {
	return &FilePositionStore{
		marginPath:  marginPath,
		futuresPath: futuresPath,
	}
}

func saveSignedSlice[T any](path string, items []T) error {
	if path == "" {
		return errors.New("store path is required")
	}
	payloadBytes, err := json.Marshal(items)
	if err != nil {
		return err
	}
	sum := sha3.Sum256(payloadBytes)
	bundle := signedPositionBundle[T]{
		Items:        items,
		Sha3Checksum: hex.EncodeToString(sum[:]),
	}
	raw, err := json.MarshalIndent(bundle, "", "  ")
	if err != nil {
		return err
	}
	tmp := path + ".tmp"
	if err := os.WriteFile(tmp, raw, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, path)
}

func loadSignedSlice[T any](path string) ([]T, error) {
	cleanPath := filepath.Clean(path)
	root, err := os.OpenRoot(filepath.Dir(cleanPath))
	if err != nil {
		if os.IsNotExist(err) {
			return []T{}, nil
		}
		return nil, err
	}
	defer root.Close()

	f, err := root.Open(filepath.Base(cleanPath))
	if err != nil {
		if os.IsNotExist(err) {
			return []T{}, nil
		}
		return nil, err
	}
	defer f.Close()

	raw, err := io.ReadAll(f)
	if err != nil {
		return nil, err
	}
	var bundle signedPositionBundle[T]
	if err := json.Unmarshal(raw, &bundle); err != nil {
		return nil, err
	}
	payloadBytes, err := json.Marshal(bundle.Items)
	if err != nil {
		return nil, err
	}
	sum := sha3.Sum256(payloadBytes)
	expected := hex.EncodeToString(sum[:])
	if subtle.ConstantTimeCompare([]byte(expected), []byte(bundle.Sha3Checksum)) != 1 {
		return nil, fmt.Errorf("position store SHA3-256 integrity check failed for %s", path)
	}
	return bundle.Items, nil
}

func (s *FilePositionStore) SaveMarginPositions(positions []MarginPosition) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	return saveSignedSlice(s.marginPath, positions)
}

func (s *FilePositionStore) LoadMarginPositions() ([]MarginPosition, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	return loadSignedSlice[MarginPosition](s.marginPath)
}

func (s *FilePositionStore) SaveFuturesPositions(positions []FuturesPosition) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	return saveSignedSlice(s.futuresPath, positions)
}

func (s *FilePositionStore) LoadFuturesPositions() ([]FuturesPosition, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	return loadSignedSlice[FuturesPosition](s.futuresPath)
}
