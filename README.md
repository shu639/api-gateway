# 轻量级 API 网关

![CI](https://github.com/shu639/api-gateway/actions/workflows/ci.yml/badge.svg)

基于 **Spring Boot 3.5 + Netty + Redis + MySQL** 实现的轻量级 API 网关，配套 **Vue 3 + Vite + TypeScript** 管理台。项目覆盖请求路由转发、API Key 鉴权、Redis 令牌桶限流、滑动窗口熔断、动态路由、异步访问日志与实时指标，适合作为 Java 后端 / 中间件方向的实践项目。

> 这是可运行的简历/学习项目，不是生产级网关。生产化前请阅读文末「已知限制」。

## 功能

- **请求路由与转发**：按路径与方法匹配；支持 Ant 风格通配、精确路径优先、多上游平滑加权轮询、前缀剥离与查询参数透传。
- **认证与限流**：API Key 鉴权，Redis + Caffeine 两级缓存；基于 Redis Lua 的令牌桶限流，支持路由默认策略与 Key 级覆盖。
- **熔断保护**：按路由的滑动窗口熔断器，支持 CLOSED / OPEN / HALF_OPEN 状态、半开单探针、管理端手动重置。
- **动态路由**：路由持久化 MySQL；管理端增删改后本实例即时生效，Redis pub/sub 通知其他实例，30s 定时兜底刷新。
- **访问日志与指标**：有界异步日志队列、批量落库、敏感查询参数脱敏；实时 QPS、错误率、P50/P95/P99 与分钟级历史。
- **管理台**：登录、仪表盘、路由管理、API Key 管理、访问日志、熔断状态与重置。
- **工程化**：单元测试 + 集成测试 + E2E 冒烟脚本；GitHub Actions 运行 MySQL/Redis service containers、前端构建与 Docker 镜像构建。

## 架构

```mermaid
flowchart LR
    Client[客户端] -->|HTTP :8080| Netty[Netty Gateway]
    Netty --> Router[路由匹配]
    Router --> Auth[API Key 鉴权<br/>Caffeine + Redis]
    Auth --> RateLimit[Redis 令牌桶限流]
    RateLimit --> Breaker[滑动窗口熔断]
    Breaker --> Proxy[Reactor Netty 转发]
    Proxy --> Upstream[上游服务]

    AdminUI[Vue 管理台] -->|/admin/api| Admin[Spring MVC 管理端 :8081]
    Admin --> MySQL[(MySQL)]
    Admin --> Redis[(Redis)]
    Admin -->|路由/Key 失效事件| Redis

    Netty --> LogQueue[有界异步日志队列]
    LogQueue --> MySQL
    Netty --> Metrics[分钟桶 + HdrHistogram]
    Metrics -->|分钟聚合| MySQL

    AdminUI -->|静态资源| Admin
```

详细模块划分、请求时序与线程模型见 [docs/architecture.md](docs/architecture.md)。

## 技术栈

| 层 | 技术 |
|---|---|
| 语言 / 运行时 | Java 21 |
| 接入层 | 原生 Netty 4.1（HTTP 编解码、聚合、空闲超时、keep-alive） |
| 应用框架 | Spring Boot 3.5.16、Spring MVC（管理端）+ 原生 Netty（网关端）同进程 |
| 上游客户端 | Reactor Netty `HttpClient` + `ConnectionProvider` 连接池 |
| 认证 / 限流 | Redis（Lettuce）、Redis Lua、Caffeine |
| 持久化 | MySQL 8.4、MyBatis-Plus 3.5.19、Flyway 11.20.3 |
| 指标 | HdrHistogram 2.1.12、内存分钟桶 |
| 管理台 | Vue 3.5、Vite 5、TypeScript、Element Plus、ECharts、Pinia、Axios |
| 文档 / 测试 | SpringDoc、JUnit 5、Mockito、AssertJ、Failsafe |

## 项目结构

```text
api-gateway/
├─ src/main/java/com/shu/gateway/
│  ├─ server/           # Netty 服务器、Handler、RequestContext、错误响应
│  ├─ router/           # 路由模型、匹配、注册表、路径重写、加权轮询、刷新
│  ├─ proxy/            # Reactor Netty 客户端、头处理、请求构建、错误映射
│  ├─ auth/             # API Key 生成/缓存/鉴权
│  ├─ ratelimit/        # Redis Lua 令牌桶
│  ├─ circuitbreaker/   # 滑动窗口熔断器
│  ├─ logging/          # 异步访问日志与脱敏
│  ├─ metrics/          # 采集、聚合、历史
│  ├─ persistence/      # 实体、Mapper、仓储
│  ├─ admin/            # 管理 API、DTO、演示上游、过滤器
│  └─ config/ common/
├─ src/main/resources/
│  ├─ db/migration/     # Flyway V1-V4
│  ├─ lua/token_bucket.lua
│  └─ static/admin/     # 前端构建产物（不入库）
├─ admin-ui/            # Vue 3 管理台
├─ scripts/             # build.ps1 / smoke.ps1
├─ docs/                # 架构与性能基准
├─ docker-compose.yml
├─ Dockerfile
└─ pom.xml / mvnw / mvnw.cmd
```

## 快速开始

### 1. 前置依赖

- JDK 21
- Node.js 24 + npm
- MySQL 8.4
- Redis 7.x（Windows 可使用 Memurai Developer；开发环境也兼容便携版 Redis 5）
- 可选：Docker / Docker Compose（仅用于依赖服务或构建镜像）

### 2. 初始化数据库

用 MySQL root 账号执行（密码请替换为你自己的）：

```sql
CREATE DATABASE IF NOT EXISTS api_gateway
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS api_gateway_test
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'gateway'@'%' IDENTIFIED BY 'gateway123';
ALTER USER 'gateway'@'%' IDENTIFIED BY 'gateway123';
GRANT ALL PRIVILEGES ON api_gateway.* TO 'gateway'@'%';
GRANT ALL PRIVILEGES ON api_gateway_test.* TO 'gateway'@'%';
FLUSH PRIVILEGES;
```

Flyway 会在应用启动时自动创建/升级表。默认连接信息见 `application.yml`，可用环境变量覆盖（见下方配置表）。

### 3. 启动 Redis

Linux / WSL：

```bash
redis-server --port 6379
```

Windows 推荐 Memurai Developer（Redis 7 协议兼容）；也可以使用便携版 Redis。确保 `127.0.0.1:6379` 可访问。

### 4. 构建与启动

一键构建前端 + 后端 Jar：

```powershell
.\scripts\build.ps1
java -jar target\api-gateway-0.0.1-SNAPSHOT.jar
```

或只启动后端进行开发（前端需单独构建到 `src/main/resources/static/admin`）：

```powershell
.\mvnw.cmd spring-boot:run
```

管理台开发模式：

```powershell
cd admin-ui
npm ci
npm run dev
```

访问地址：

- 网关：<http://127.0.0.1:8080>
- 管理端：<http://127.0.0.1:8081/admin/>（默认令牌 `admin-secret`）
- Swagger：<http://127.0.0.1:8081/swagger-ui/index.html>
- Vite 开发服务器：<http://127.0.0.1:5173/admin/>

> 管理端默认只绑定 `127.0.0.1`。在 Docker 中如需从宿主机访问，请设置 `SERVER_ADDRESS=0.0.0.0` 并谨慎暴露端口。

### 5. 演示：创建路由并调用

```bash
curl -X POST http://127.0.0.1:8081/admin/api/routes \
  -H "X-Admin-Token: admin-secret" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "demo",
    "pathPattern": "/demo/**",
    "method": "ALL",
    "stripPrefix": "/demo",
    "authRequired": false,
    "timeoutMs": 3000,
    "retryCount": 0,
    "rateLimitQps": 0,
    "rateLimitBurst": 0,
    "circuitBreakerEnabled": false,
    "upstreams": [{"url": "http://127.0.0.1:8081/demo", "weight": 1, "enabled": true}],
    "enabled": true
  }'

curl 'http://127.0.0.1:8080/demo/echo?x=1'
```

演示上游位于管理端 `/demo/echo`、`/demo/delay/{ms}`、`/demo/status/{code}`，仅用于本地验证。

### 6. API Key 与受保护路由

创建 Key（**明文只在创建响应中出现一次**）：

```bash
curl -X POST http://127.0.0.1:8081/admin/api/keys \
  -H "X-Admin-Token: admin-secret" \
  -H "Content-Type: application/json" \
  -d '{"name": "demo-key", "enabled": true}'
```

再创建 `authRequired=true` 的路由，例如 `/secure/**`，请求时带：

```bash
curl -H "X-API-Key: <plaintext-key>" http://127.0.0.1:8080/secure/echo
```

### 7. 限流与熔断演示

- 创建 `rateLimitQps=1, rateLimitBurst=1` 的路由，连续请求两次，第二次返回 `429` 与 `Retry-After`。
- 创建 `circuitBreakerEnabled=true, circuitBreakerMinCalls=1` 的路由，访问 `/status/500` 触发上游 500，下一次请求返回 `503 CIRCUIT_OPEN`；等待 `circuitBreakerOpenMs` 后半开，成功请求可恢复。
- 在管理台「熔断状态」页面可查看并手动重置。

更完整的自动化验证：

```powershell
# 应用已启动时执行
.\scripts\smoke.ps1
```

## 配置

所有关键配置都支持环境变量覆盖（Spring Boot 不会自动读取 `.env`，请用 shell 环境变量或部署平台注入）：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `GW_PORT` | `8080` | 网关端口 |
| `GW_BIND_ADDRESS` | `0.0.0.0` | 网关绑定地址 |
| `GW_ADMIN_TOKEN` | `admin-secret` | 管理端令牌，生产必须修改 |
| `GW_DB_URL` | `jdbc:mysql://127.0.0.1:3306/api_gateway?...` | JDBC URL |
| `GW_DB_USERNAME` | `gateway` | 数据库用户 |
| `GW_DB_PASSWORD` | `gateway123` | 数据库密码 |
| `GW_REDIS_HOST` / `GW_REDIS_PORT` | `127.0.0.1` / `6379` | Redis 地址 |
| `GW_REDIS_PASSWORD` | 空 | Redis 密码 |
| `GW_REDIS_DATABASE` | `0` | Redis DB（测试使用 15） |
| `SERVER_ADDRESS` | `127.0.0.1` | 管理端绑定地址 |
| `SERVER_PORT` | `8081` | 管理端端口 |

`.env.example` 提供了示例值。更多参数见 `src/main/resources/application.yml`。

## 数据库与 Redis Key

Flyway 迁移：

- `V1__init_route.sql`：`gateway_route`、`gateway_upstream`
- `V2__api_key.sql`：`gateway_api_key`
- `V3__access_log.sql`：`gateway_access_log`
- `V4__metrics.sql`：`gateway_metrics_minute`

Redis：

- `gw:apikey:{sha256}`：API Key 校验缓存（TTL 300s；负缓存 30s）
- `gw:rl:{routeId}:{key:id | ip:clientIp}`：令牌桶状态
- `gw:route:refresh` / `gw:apikey:invalidate`：配置刷新与缓存失效 pub/sub

## 测试

```powershell
# 单元测试（无需 MySQL/Redis）
.\mvnw.cmd test

# 集成测试（需要 MySQL 的 api_gateway_test 与 Redis DB 15）
.\mvnw.cmd verify -Pintegration

# 前端类型检查 + 生产构建
cd admin-ui
npm ci
npm run build
```

集成测试覆盖：路由 CRUD、动态刷新、网关转发、API Key、限流、熔断、访问日志、指标 API。`scripts/smoke.ps1` 覆盖一轮端到端演示矩阵。

## CI

GitHub Actions（`.github/workflows/ci.yml`）包含：

- 后端单元测试
- 后端集成测试（MySQL 8.4 + Redis 7.4 service containers）
- 前端 `npm ci` + 类型检查 + 构建
- Docker 多阶段镜像构建校验

## Docker

```bash
docker compose up -d          # 本地依赖：MySQL + Redis
docker build -t api-gateway .
docker run --rm -p 8080:8080 -p 8081:8081 \
  -e SERVER_ADDRESS=0.0.0.0 \
  -e GW_DB_URL='jdbc:mysql://host.docker.internal:3306/api_gateway?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC' \
  -e GW_REDIS_HOST=host.docker.internal \
  -e GW_ADMIN_TOKEN='change-me' \
  api-gateway
```

## 性能

在 Windows 11、Java 21、本机回环、网关与 Spring MVC 演示上游同 JVM 的条件下，autocannon 50 并发 10 秒、路由未启用鉴权/限流/熔断：

- 平均 **6095 RPS**
- P50 **5 ms**，P99 **69 ms**
- 0 错误

详细环境、命令与解读见 [docs/benchmark.md](docs/benchmark.md)。该数字仅用于项目自测，不代表生产容量。

## 设计要点

- **入站原生 Netty**：`HttpServerCodec` + `HttpObjectAggregator` + `HttpServerKeepAliveHandler`；业务 Handler 挂载独立 `DefaultEventExecutorGroup`，避免阻塞 EventLoop。
- **出站 Reactor Netty**：连接池、连接超时、响应超时、HTTP/HTTPS 支持；对连接失败/超时做明确错误映射。
- **路由快照**：`volatile` 不可变列表原子替换；管理端在事务提交后刷新并发布 Redis 事件；定时兜底。
- **令牌桶**：Lua 内使用 Redis `TIME`，原子补充令牌并返回剩余量与重试时间；支持 fail-open/fail-closed。
- **熔断**：滑动窗口失败率 + 半开单探针；仅统计上游失败，不把 401/429 计入熔断。
- **可观测性**：访问日志有界队列 + 批量落库；指标使用分钟桶 + HdrHistogram，异步聚合到 MySQL。
- **多级缓存**：API Key 先查 Caffeine，再查 Redis，最后回源 MySQL；管理端变更后主动失效并广播。

## 已知限制

- 入站仅支持 HTTP/1.1，不做 TLS 终止、WebSocket、HTTP/2。
- 请求/响应采用聚合转发，不提供流式代理；请求体默认上限 2MB，响应体上限 10MB。
- 熔断器、实时指标与令牌桶状态为单实例内存/Redis 状态；多实例下熔断与实时指标各自独立。
- 管理端使用共享 Admin Token，不包含用户体系、RBAC 与审计日志。
- 管理端默认绑定回环地址；生产部署请置于反向代理/内网，并使用环境变量替换默认令牌与数据库密码。
- Memurai Developer/便携版 Redis 仅用于开发；生产请使用受支持的 Redis 版本并开启访问控制。
- 访问日志不记录请求体、Cookie、Authorization 或明文 API Key；查询参数中的 `token/key/secret/password` 会脱敏。

## License

[MIT](LICENSE)
