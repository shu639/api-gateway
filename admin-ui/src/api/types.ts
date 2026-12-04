export interface ApiResponse<T> {
  code: string
  message: string
  data: T
  traceId: string | null
}

export type RouteMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE' | 'HEAD' | 'OPTIONS' | 'ALL'

export interface Upstream {
  id?: number
  url: string
  weight: number
  enabled: boolean
}

export interface GatewayRoute {
  id: number
  name: string
  pathPattern: string
  method: string
  stripPrefix: string | null
  authRequired: boolean
  timeoutMs: number
  retryCount: number
  rateLimitQps: number
  rateLimitBurst: number
  circuitBreakerEnabled: boolean
  circuitBreakerWindowSize: number
  circuitBreakerMinCalls: number
  circuitBreakerFailureRate: number
  circuitBreakerOpenMs: number
  upstreams: Upstream[]
  enabled: boolean
  createdAt: string
  updatedAt: string
}

export interface RouteRequest {
  name: string
  pathPattern: string
  method: RouteMethod
  stripPrefix: string | null
  authRequired: boolean
  timeoutMs: number
  retryCount: number
  rateLimitQps: number
  rateLimitBurst: number
  circuitBreakerEnabled: boolean
  circuitBreakerWindowSize: number
  circuitBreakerMinCalls: number
  circuitBreakerFailureRate: number
  circuitBreakerOpenMs: number
  upstreams: Array<Pick<Upstream, 'url' | 'weight' | 'enabled'>>
  enabled: boolean
}

export interface ApiKey {
  id: number
  keyPrefix: string
  name: string
  enabled: boolean
  expiresAt: string | null
  rateLimitQps: number
  rateLimitBurst: number
  createdAt: string
  updatedAt: string
}

export interface ApiKeyCreate extends ApiKey {
  plaintextKey: string
}

export interface ApiKeyRequest {
  name: string
  enabled: boolean
  expiresAt: string | null
  rateLimitQps: number
  rateLimitBurst: number
}

export interface MetricsOverview {
  qps: number
  requests: number
  errors: number
  errorRate: number
  avgLatencyMs: number
  p50Ms: number
  p95Ms: number
  p99Ms: number
  activeRoutes: number
  uptimeSeconds: number
  timestamp: string
}

export interface RouteMetrics {
  routeId: number
  routeName: string
  qps: number
  requests: number
  errors: number
  errorRate: number
  avgLatencyMs: number
  p50Ms: number
  p95Ms: number
  p99Ms: number
}

export interface MetricsHistory {
  minuteStart: string
  requestCount: number
  errorCount: number
  qps: number
  avgLatencyMs: number
  p50Ms: number
  p95Ms: number
  p99Ms: number
}

export interface AccessLog {
  id: number
  traceId: string
  routeId: number | null
  apiKeyId: number | null
  method: string
  requestPath: string
  queryString: string | null
  clientIp: string
  httpStatus: number
  upstreamHttpStatus: number | null
  latencyMs: number
  upstreamLatencyMs: number | null
  requestBytes: number
  responseBytes: number
  errorMessage: string | null
  createdAt: string
}

export interface PageResult<T> {
  total: number
  page: number
  size: number
  records: T[]
}

export interface CircuitBreaker {
  routeId: number
  routeName: string
  state: string
  windowSize: number
  minCalls: number
  failureRateThreshold: number
  totalCalls: number
  failures: number
  retryAfterMs: number
}
