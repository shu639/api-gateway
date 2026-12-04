# 架构说明

## 1. 总体结构

网关采用单进程、双端口设计：

- **Netty Gateway `:8080`**：面向上游流量，负责路由匹配、鉴权、限流、熔断与转发。
- **Spring MVC Admin `:8081`**：面向管理台，提供路由、API Key、日志、指标与熔断管理接口，并托管 Vue 构建产物。
- **Vue 3 管理台**：开发时由 Vite `:5173` 提供并代理管理 API；生产构建后由管理端在 `/admin/` 提供。

```mermaid
flowchart LR
    Client[客户端] -->|HTTP :8080| Netty[Netty Gateway]
    Netty --> Router[路由匹配]
    Router --> Auth[API Key 鉴权]
    Auth --> RL[Redis 限流]
    RL --> CB[熔断器]
    CB --> Proxy[Reactor Netty 转发]
    Proxy --> Upstream[上游服务]

    AdminUI[Vue 管理台] -->|/admin/api| Admin[Spring MVC 管理端 :8081]
    Admin --> MySQL[(MySQL)]
    Admin --> Redis[(Redis)]
    Admin -->|发布刷新事件| Redis

    Netty --> LogQueue[异步日志队列]
    LogQueue --> MySQL
    Netty --> Metrics[内存指标]
    Metrics -->|分钟聚合| MySQL
```

## 2. 请求链路

```mermaid
sequenceDiagram
    participant C as Client
    participant N as Netty Gateway
    participant R as RouteRegistry
    participant A as ApiKeyService
    participant L as RateLimiter
    participant B as CircuitBreaker
    participant P as UpstreamClient
    participant U as Upstream

    C->>N: HTTP Request
    N->>N: 生成 traceId / 解析客户端 IP
    N->>R: match(path, method)
    R-->>N: CompiledRoute
    N->>A: authenticate(route, headers)
    A-->>N: ApiKeyPrincipal
    N->>L: tryAcquire(route, principal)
    L-->>N: allowed / 429
    N->>B: tryAcquire(route)
    B-->>N: allowed / 503
    N->>P: forward(route, request)
    P->>U: HTTP Request
    U-->>P: HTTP Response
    P-->>N: ProxyResponse
    N->>N: 指标采集 + 异步访问日志入队
    N-->>C: HTTP Response
```

关键顺序：**路由 → 鉴权 → 限流 → 熔断 → 转发**。拒绝请求也要记录指标与访问日志（4xx 不计入熔断失败率）。

## 3. 模块划分

| 模块 | 职责 |
|---|---|
| `server` | 原生 Netty HTTP 服务器、管道配置、请求上下文、响应写回、优雅关闭 |
| `router` | 路由领域模型、AntPathMatcher 匹配、优先级、路径重写、加权轮询、不可变注册表 |
| `proxy` | Reactor Netty 上游客户端、连接池、逐跳头过滤、超时与错误映射 |
| `auth` | API Key 生成/摘要、Redis + Caffeine 多级缓存、鉴权服务 |
| `ratelimit` | Redis Lua 令牌桶、按路由/Key 策略解析、故障降级 |
| `circuitbreaker` | 滑动窗口、失败率统计、CLOSED/OPEN/HALF_OPEN 状态机 |
| `logging` | 有界异步访问日志队列、批量写入、脱敏、丢弃计数 |
| `metrics` | 秒级 QPS、分钟桶、HdrHistogram 延迟分位、历史聚合 |
| `persistence` | MyBatis-Plus 实体/Mapper、路由仓储、数据库转换 |
| `admin` | 管理 API、参数校验、统一响应、演示上游、SpringDoc |
| `config` / `common` | 配置属性、Redis/MyBatis/Web 配置、错误码与工具类 |

## 4. 动态路由

- MySQL 是路由配置的唯一事实来源。
- 管理端修改路由后，在**事务提交后**重建不可变快照，并发布 Redis `gw:route:refresh`。
- 其他实例订阅该频道后重载；另有定时版本轮询兜底，Redis 不可用时仍能生效。
- 运行中的请求持有旧快照，新请求使用新快照，避免读写竞争。

## 5. 线程与背压

- Netty boss 1 个线程、worker 为 CPU×2，业务 Handler 挂载到独立 `DefaultEventExecutorGroup`，Redis/MySQL 阻塞调用不占用 EventLoop。
- 全局 in-flight `Semaphore` 限制并发请求，超过上限快速返回 503。
- 请求体由 `HttpObjectAggregator` 限制大小；响应体有上限，超限返回 502。
- 访问日志使用有界 `ArrayBlockingQueue`，满时丢弃并计数，绝不阻塞请求。

## 6. 存储设计

### MySQL

- `gateway_route` / `gateway_upstream`：路由与上游实例。
- `gateway_api_key`：API Key 摘要、前缀、过期时间与限流覆盖值。
- `gateway_access_log`：异步访问日志（不含认证头与请求体）。
- `gateway_metrics_minute`：分钟级指标聚合，`route_id=0` 表示全局。
- `gateway_route_revision`：路由配置版本，用于多实例兜底刷新。

### Redis

- `gw:apikey:{sha256}`：API Key 校验缓存，TTL 300s。
- `gw:rl:{routeId}:{subject}`：令牌桶状态，subject 为 Key ID 或客户端 IP。
- `gw:route:refresh` / `gw:apikey:invalidate`：配置与缓存失效通知。

## 7. 轻量定位与限制

- 入站仅支持 HTTP/1.1，不做 TLS 终止、WebSocket 或 HTTP/2。
- 请求/响应采用聚合转发，不提供流式代理。
- 熔断状态与实时指标为单实例内存状态；多实例下各实例独立。
- 管理台使用共享 Admin Token，不包含完整用户体系与 RBAC。
- Memurai / 便携 Redis 仅用于本地开发；生产应使用受支持的 Redis 版本并开启访问控制。
