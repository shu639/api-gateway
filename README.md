# 轻量级 API 网关

基于 **Spring Boot 3.5 + Netty + Redis + MySQL** 实现的轻量级 API 网关，配套 Vue 3 管理台。项目目标是完整覆盖请求路由转发、API Key 鉴权、分布式限流、熔断保护、动态路由与请求日志/指标统计，并保持实现可读、可测试、可演示。

## 核心功能

- **请求路由与转发**：按路径与方法匹配，支持通配路径、优先级、多上游加权轮询、前缀剥离与请求头处理。
- **认证与限流**：API Key 认证，Redis + Caffeine 多级缓存；基于 Redis Lua 令牌桶的按路由/Key 限流。
- **熔断保护**：按路由的滑动窗口熔断器，支持 CLOSED / OPEN / HALF_OPEN 状态与半开探测。
- **动态路由**：路由持久化 MySQL，管理端运行时增删改；Redis 发布订阅 + 定时兜底刷新，无需重启。
- **访问日志与指标**：有界异步日志队列、批量落库；实时 QPS、错误率、p50/p95/p99 延迟与分钟级历史。
- **Vue 管理台**：登录、仪表盘、路由管理、API Key 管理、日志查询、熔断状态与重置。

## 技术栈

- Java 21 / Spring Boot 3.5
- 原生 Netty（入站 HTTP 服务器）
- Reactor Netty（上游异步 HTTP 客户端）
- MyBatis-Plus + MySQL 8.4 + Flyway
- Redis（Lettuce）+ Caffeine
- Vue 3 + Vite + TypeScript + Element Plus + ECharts

## 文档

- [架构说明](docs/architecture.md)

## 项目状态

开发中。架构、接口与部署说明将在后续提交中补充。
