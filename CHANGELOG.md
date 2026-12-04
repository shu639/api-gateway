# Changelog

## 1.0.0 — 2026-12-04

首个可运行版本，围绕「轻量级 API 网关」简历项目完成端到端实现。

### Added

- 原生 Netty HTTP 接入层：HTTP 编解码、请求聚合、请求体上限、空闲连接、keep-alive、优雅关闭。
- 路由核心：Ant 风格路径匹配、方法过滤、精确路径优先、不可变路由快照、前缀剥离、平滑加权轮询。
- 动态路由：MySQL 持久化、管理端 CRUD、事务提交后刷新、Redis pub/sub 多实例同步、定时兜底刷新。
- 上游转发：Reactor Netty 连接池、逐跳头过滤、X-Forwarded-* 注入、X-API-Key 剥离、502/504 错误映射、幂等请求重试。
- API Key 鉴权：SHA-256 摘要存储、一次性明文返回、禁用/过期判断、Caffeine + Redis 多级缓存、缓存主动失效与广播。
- 限流：Redis Lua 令牌桶、按路由默认策略与 Key 级覆盖、429 与限流响应头、fail-open/fail-closed。
- 熔断：滑动窗口失败率、CLOSED/OPEN/HALF_OPEN 状态机、半开单探针、管理端查询与重置。
- 访问日志：有界异步队列、批量落库、丢弃计数、敏感查询参数脱敏、分页筛选接口。
- 指标：全局/路由级分钟桶、实时 QPS、错误率、P50/P95/P99、分钟聚合持久化、历史查询。
- Vue 3 管理台：登录、仪表盘、路由管理、API Key、访问日志、熔断状态与重置。
- 工程化：Flyway V1-V4、Docker Compose、多阶段 Dockerfile、GitHub Actions（单测/集成/前端/镜像）、E2E 冒烟脚本、性能基准。

### Fixed

- 校准 HEAD/204/304 响应长度语义。
- 拒绝 Content-Length 与 Transfer-Encoding 并存的歧义请求。
- 修复登录校验被旧令牌覆盖、日志空时间参数发送问题。

### Known limitations

- 仅 HTTP/1.1，聚合转发，不做 TLS/WebSocket/HTTP2。
- 熔断与实时指标为单实例状态。
- 管理端共享令牌，无完整用户体系与 RBAC。
- 开发环境使用的 Memurai/便携版 Redis 不适用于生产。
