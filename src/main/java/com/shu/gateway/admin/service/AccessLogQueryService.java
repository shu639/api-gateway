package com.shu.gateway.admin.service;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shu.gateway.admin.dto.AccessLogResponse;
import com.shu.gateway.admin.dto.PageResponse;
import com.shu.gateway.persistence.entity.GatewayAccessLog;
import com.shu.gateway.persistence.mapper.GatewayAccessLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccessLogQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final GatewayAccessLogMapper accessLogMapper;

    public PageResponse<AccessLogResponse> query(Long routeId,
                                                 Integer status,
                                                 Long apiKeyId,
                                                 LocalDateTime from,
                                                 LocalDateTime to,
                                                 int page,
                                                 int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);

        Page<GatewayAccessLog> result = accessLogMapper.selectPage(
                new Page<>(safePage, safeSize),
                Wrappers.<GatewayAccessLog>lambdaQuery()
                        .eq(routeId != null, GatewayAccessLog::getRouteId, routeId)
                        .eq(status != null, GatewayAccessLog::getHttpStatus, status)
                        .eq(apiKeyId != null, GatewayAccessLog::getApiKeyId, apiKeyId)
                        .ge(from != null, GatewayAccessLog::getCreatedAt, from)
                        .le(to != null, GatewayAccessLog::getCreatedAt, to)
                        .orderByDesc(GatewayAccessLog::getId));

        return new PageResponse<>(
                result.getTotal(),
                result.getCurrent(),
                result.getSize(),
                result.getRecords().stream().map(this::toResponse).toList());
    }

    private AccessLogResponse toResponse(GatewayAccessLog log) {
        return new AccessLogResponse(
                log.getId(),
                log.getTraceId(),
                log.getRouteId(),
                log.getApiKeyId(),
                log.getMethod(),
                log.getRequestPath(),
                log.getQueryString(),
                log.getClientIp(),
                log.getHttpStatus() == null ? 0 : log.getHttpStatus(),
                log.getUpstreamHttpStatus(),
                log.getLatencyMs() == null ? 0 : log.getLatencyMs(),
                log.getUpstreamLatencyMs(),
                log.getRequestBytes() == null ? 0 : log.getRequestBytes(),
                log.getResponseBytes() == null ? 0 : log.getResponseBytes(),
                log.getErrorMessage(),
                log.getCreatedAt());
    }
}
