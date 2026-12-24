import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// Dynamic environment-driven configuration (zero hardcoded URLs or secrets)
const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/+$/, '');
const TARGET_VUS = Number(__ENV.TARGET_VUS || 5000);
const RAMP_UP = __ENV.RAMP_UP || '2m';
const STEADY_STATE = __ENV.STEADY_STATE || '5m';
const RAMP_DOWN = __ENV.RAMP_DOWN || '1m';
const SYMBOL = __ENV.TEST_SYMBOL || 'BTC-USDT';
const AUTH_TOKEN = __ENV.AUTH_TOKEN || '';

const errorRate = new Rate('oenexa_error_rate');
const tickerLatency = new Trend('oenexa_ticker_latency_ms');
const orderLatency = new Trend('oenexa_order_latency_ms');

// Models 1M daily active users (~5,000-20,000 concurrent VUs per regional cluster across 3 regions)
export const options = {
  scenarios: {
    market_data_readers: {
      executor: 'ramping-vus',
      startVUs: 10,
      stages: [
        { duration: RAMP_UP, target: Math.floor(TARGET_VUS * 0.7) },
        { duration: STEADY_STATE, target: Math.floor(TARGET_VUS * 0.7) },
        { duration: RAMP_DOWN, target: 0 },
      ],
      exec: 'marketDataFlow',
    },
    active_traders: {
      executor: 'ramping-vus',
      startVUs: 5,
      stages: [
        { duration: RAMP_UP, target: Math.floor(TARGET_VUS * 0.3) },
        { duration: STEADY_STATE, target: Math.floor(TARGET_VUS * 0.3) },
        { duration: RAMP_DOWN, target: 0 },
      ],
      exec: 'tradingAndIntelligenceFlow',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<250', 'p(99)<500'],
    oenexa_error_rate: ['rate<0.01'],
    oenexa_ticker_latency_ms: ['p(95)<150'],
    oenexa_order_latency_ms: ['p(95)<250'],
  },
};

function buildHeaders() {
  const headers = {
    'Content-Type': 'application/json',
    'X-Correlation-Id': `k6-${__VU}-${__ITER}-${Date.now()}`,
  };
  if (AUTH_TOKEN) {
    headers['Authorization'] = `Bearer ${AUTH_TOKEN}`;
  }
  return headers;
}

export function marketDataFlow() {
  const headers = buildHeaders();
  const res = http.get(`${BASE_URL}/api/v1/exchanges/BINANCE/ticker/${SYMBOL}`, { headers });
  tickerLatency.add(res.timings.duration);
  const ok = check(res, {
    'ticker status 200': (r) => r.status === 200,
    'region header present': (r) => Boolean(r.headers['X-Oenexa-Region'] || r.headers['x-oenexa-region']),
  });
  errorRate.add(!ok);
  sleep(0.5);
}

export function tradingAndIntelligenceFlow() {
  const headers = buildHeaders();
  const statusRes = http.get(`${BASE_URL}/api/v1/bots/status`, { headers });
  const okStatus = check(statusRes, {
    'bots status 200': (r) => r.status === 200,
  });

  if (AUTH_TOKEN) {
    const payload = JSON.stringify({
      symbol: SYMBOL,
      exchangeId: 'BINANCE',
      portfolioUsdt: 10000,
      riskProfile: 'BALANCED',
    });
    const aiRes = http.post(`${BASE_URL}/api/v1/ai-assistant/analyze`, payload, { headers });
    orderLatency.add(aiRes.timings.duration);
    const okAi = check(aiRes, {
      'ai analyze 200': (r) => r.status === 200,
    });
    errorRate.add(!(okStatus && okAi));
  } else {
    errorRate.add(!okStatus);
  }
  sleep(1);
}
