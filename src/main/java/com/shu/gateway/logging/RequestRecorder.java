package com.shu.gateway.logging;

import java.time.Instant;

import com.shu.gateway.auth.ApiKeyPrincipal;
import com.shu.gateway.common.ErrorCode;
import com.shu.gateway.metrics.MetricsCollector;
import com.shu.gateway.router.RouteDefinition;
import com.shu.gateway.server.RequestContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RequestRecorder {

    private final AccessLogService accessLogService;
    private final MetricsCollector metricsCollector;

    public void record(RequestContext context,
                       RouteDefinition route,
                       ApiKeyPrincipal principal,
                       int status,
                       Integer upstreamStatus,
                       int responseBytes,
                       String errorMessage) {
        long latencyMs = Math.max(0,
                (System.nanoTime() - context.startNanos()) / 1_000_000);
        metricsCollector.record(route == null ? null : route.id(), status, latencyMs);
        accessLogService.record(new AccessLogEvent(
                context.traceId(),
                route == null ? null : route.id(),
                principal == null ? null : principal.id(),
                context.method(),
                context.path(),
                QueryStringSanitizer.sanitize(context.query()),
                context.clientIp(),
                status,
                upstreamStatus,
                latencyMs,
                null,
                context.requestBytes(),
                responseBytes,
                errorMessage,
                Instant.now()));
    }

    public void recordError(RequestContext context,
                            RouteDefinition route,
                            ApiKeyPrincipal principal,
                            ErrorCode errorCode) {
        record(context, route, principal, errorCode.getStatus(), null, 0, errorCode.name());
    }
}
