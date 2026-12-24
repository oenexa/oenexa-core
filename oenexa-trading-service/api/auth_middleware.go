package api

import (
	"crypto/hmac"
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"math"
	"net/http"
	"os"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
)

const (
	HeaderGatewayTimestamp = "X-Oenexa-Gateway-Timestamp"
	HeaderGatewaySignature = "X-Oenexa-Gateway-Signature"
	defaultMaxSkewMs       = int64(300_000)
)

// SignGatewayIdentityHeaders produces the canonical HMAC-SHA256 signature matching
// oenexa-security-common's GatewayTrustVerifier.
func SignGatewayIdentityHeaders(subjectUUID, userID, roles string, timestampMs int64, sharedSecret string) string {
	canonical := fmt.Sprintf("%s|%s|%s|%d", subjectUUID, userID, roles, timestampMs)
	mac := hmac.New(sha256.New, []byte(sharedSecret))
	_, _ = mac.Write([]byte(canonical))
	return hex.EncodeToString(mac.Sum(nil))
}

// GatewayTrustMiddleware enforces signed API Gateway identity headers when OENEXA_GATEWAY_TRUST_SECRET is configured.
// When the env var is unset (standalone local dev/tests), requests pass through cleanly.
func GatewayTrustMiddleware(trustSecret string) gin.HandlerFunc {
	secret := strings.TrimSpace(trustSecret)
	return func(c *gin.Context) {
		if secret == "" {
			c.Next()
			return
		}
		sub := strings.TrimSpace(c.GetHeader("X-Oenexa-Sub"))
		userID := strings.TrimSpace(c.GetHeader("X-User-Id"))
		roles := strings.TrimSpace(c.GetHeader("X-User-Roles"))
		tsRaw := strings.TrimSpace(c.GetHeader(HeaderGatewayTimestamp))
		sig := strings.TrimSpace(c.GetHeader(HeaderGatewaySignature))

		if (sub == "" && userID == "") || tsRaw == "" || sig == "" {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "missing signed gateway identity headers"})
			return
		}
		tsMs, err := strconv.ParseInt(tsRaw, 10, 64)
		if err != nil {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "invalid gateway timestamp"})
			return
		}
		nowMs := time.Now().UnixMilli()
		if int64(math.Abs(float64(nowMs-tsMs))) > defaultMaxSkewMs {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "gateway signature timestamp expired"})
			return
		}

		expected := SignGatewayIdentityHeaders(sub, userID, roles, tsMs, secret)
		if !hmac.Equal([]byte(expected), []byte(sig)) {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "invalid gateway trust signature"})
			return
		}

		c.Set("authenticatedSub", sub)
		c.Set("authenticatedUserId", userID)
		c.Set("authenticatedRoles", roles)
		c.Next()
	}
}

func loadGatewayTrustSecret() string {
	return strings.TrimSpace(os.Getenv("OENEXA_GATEWAY_TRUST_SECRET"))
}
