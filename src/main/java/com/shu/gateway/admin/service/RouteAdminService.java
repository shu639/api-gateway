package com.shu.gateway.admin.service;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shu.gateway.admin.dto.RouteRequest;
import com.shu.gateway.admin.dto.RouteResponse;
import com.shu.gateway.persistence.entity.GatewayRoute;
import com.shu.gateway.persistence.entity.GatewayUpstream;
import com.shu.gateway.persistence.mapper.GatewayRouteMapper;
import com.shu.gateway.persistence.mapper.GatewayUpstreamMapper;
import com.shu.gateway.router.RouteRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RouteAdminService {

    private final GatewayRouteMapper routeMapper;
    private final GatewayUpstreamMapper upstreamMapper;
    private final RouteRefreshService routeRefreshService;

    public List<RouteResponse> list() {
        List<GatewayRoute> routes = routeMapper.selectList(
                Wrappers.<GatewayRoute>lambdaQuery().orderByAsc(GatewayRoute::getId));
        if (routes.isEmpty()) {
            return List.of();
        }
        Map<Long, List<GatewayUpstream>> upstreams = loadUpstreams(
                routes.stream().map(GatewayRoute::getId).toList());
        return routes.stream()
                .map(route -> toResponse(route, upstreams.getOrDefault(route.getId(), List.of())))
                .toList();
    }

    public RouteResponse get(Long id) {
        GatewayRoute route = requireRoute(id);
        return toResponse(route, upstreamsOf(id));
    }

    @Transactional
    public RouteResponse create(RouteRequest request) {
        List<GatewayUpstream> upstreams = buildUpstreams(request);
        GatewayRoute route = new GatewayRoute();
        apply(route, request);
        routeMapper.insert(route);
        insertUpstreams(route.getId(), upstreams);
        routeRefreshService.refreshAfterCommit();
        return toResponse(route, upstreams);
    }

    @Transactional
    public RouteResponse update(Long id, RouteRequest request) {
        GatewayRoute route = requireRoute(id);
        List<GatewayUpstream> upstreams = buildUpstreams(request);
        apply(route, request);
        routeMapper.updateById(route);
        upstreamMapper.delete(Wrappers.<GatewayUpstream>lambdaQuery()
                .eq(GatewayUpstream::getRouteId, id));
        insertUpstreams(id, upstreams);
        GatewayRoute updated = requireRoute(id);
        routeRefreshService.refreshAfterCommit();
        return toResponse(updated, upstreams);
    }

    @Transactional
    public void delete(Long id) {
        requireRoute(id);
        upstreamMapper.delete(Wrappers.<GatewayUpstream>lambdaQuery()
                .eq(GatewayUpstream::getRouteId, id));
        routeMapper.deleteById(id);
        routeRefreshService.refreshAfterCommit();
    }

    @Transactional
    public RouteResponse setEnabled(Long id, boolean enabled) {
        GatewayRoute route = requireRoute(id);
        route.setEnabled(enabled);
        routeMapper.updateById(route);
        routeRefreshService.refreshAfterCommit();
        return toResponse(requireRoute(id), upstreamsOf(id));
    }

    private void apply(GatewayRoute route, RouteRequest request) {
        route.setName(request.name().trim());
        route.setPathPattern(request.pathPattern().trim());
        route.setHttpMethod(request.method().name());
        route.setStripPrefix(normalizeStripPrefix(request.stripPrefix()));
        route.setAuthRequired(Boolean.TRUE.equals(request.authRequired()));
        route.setTimeoutMs(valueOrDefault(request.timeoutMs(), 3000));
        route.setRetryCount(valueOrDefault(request.retryCount(), 0));

        int qps = valueOrDefault(request.rateLimitQps(), 0);
        int burst = valueOrDefault(request.rateLimitBurst(), 0);
        if (qps <= 0) {
            burst = 0;
        } else if (burst <= 0) {
            burst = qps;
        }
        route.setRateLimitQps(qps);
        route.setRateLimitBurst(burst);

        route.setCbEnabled(Boolean.TRUE.equals(request.circuitBreakerEnabled()));
        int windowSize = valueOrDefault(request.circuitBreakerWindowSize(), 20);
        int minCalls = Math.min(valueOrDefault(request.circuitBreakerMinCalls(), 10), windowSize);
        route.setCbWindowSize(windowSize);
        route.setCbMinCalls(minCalls);
        route.setCbFailureRate(valueOrDefault(request.circuitBreakerFailureRate(), 50));
        route.setCbOpenMs(valueOrDefault(request.circuitBreakerOpenMs(), 10000));
        route.setEnabled(request.enabled() == null || request.enabled());
        route.setUpdatedAt(null);
    }

    private List<GatewayUpstream> buildUpstreams(RouteRequest request) {
        if (request.upstreams() == null || request.upstreams().isEmpty()) {
            throw new IllegalArgumentException("At least one upstream is required");
        }
        List<GatewayUpstream> upstreams = request.upstreams().stream()
                .map(this::toUpstream)
                .toList();
        if (upstreams.stream().noneMatch(upstream -> Boolean.TRUE.equals(upstream.getEnabled()))) {
            throw new IllegalArgumentException("At least one enabled upstream is required");
        }
        return upstreams;
    }

    private GatewayUpstream toUpstream(RouteRequest.UpstreamRequest request) {
        validateUpstreamUrl(request.url());
        GatewayUpstream upstream = new GatewayUpstream();
        upstream.setUrl(request.url().trim());
        upstream.setWeight(valueOrDefault(request.weight(), 1));
        upstream.setEnabled(request.enabled() == null || request.enabled());
        return upstream;
    }

    private void insertUpstreams(Long routeId, List<GatewayUpstream> upstreams) {
        for (GatewayUpstream upstream : upstreams) {
            upstream.setRouteId(routeId);
            upstreamMapper.insert(upstream);
        }
    }

    private Map<Long, List<GatewayUpstream>> loadUpstreams(List<Long> routeIds) {
        return upstreamMapper.selectList(Wrappers.<GatewayUpstream>lambdaQuery()
                        .in(GatewayUpstream::getRouteId, routeIds)
                        .orderByAsc(GatewayUpstream::getId))
                .stream()
                .collect(Collectors.groupingBy(GatewayUpstream::getRouteId));
    }

    private List<GatewayUpstream> upstreamsOf(Long routeId) {
        return upstreamMapper.selectList(Wrappers.<GatewayUpstream>lambdaQuery()
                .eq(GatewayUpstream::getRouteId, routeId)
                .orderByAsc(GatewayUpstream::getId));
    }

    private GatewayRoute requireRoute(Long id) {
        GatewayRoute route = routeMapper.selectById(id);
        if (route == null) {
            throw new NoSuchElementException("Route not found: " + id);
        }
        return route;
    }

    private RouteResponse toResponse(GatewayRoute route, List<GatewayUpstream> upstreams) {
        List<RouteResponse.UpstreamResponse> upstreamResponses = upstreams.stream()
                .map(upstream -> new RouteResponse.UpstreamResponse(
                        upstream.getId(),
                        upstream.getUrl(),
                        valueOrDefault(upstream.getWeight(), 1),
                        Boolean.TRUE.equals(upstream.getEnabled())))
                .toList();

        return new RouteResponse(
                route.getId(),
                route.getName(),
                route.getPathPattern(),
                route.getHttpMethod(),
                route.getStripPrefix(),
                Boolean.TRUE.equals(route.getAuthRequired()),
                valueOrDefault(route.getTimeoutMs(), 3000),
                valueOrDefault(route.getRetryCount(), 0),
                valueOrDefault(route.getRateLimitQps(), 0),
                valueOrDefault(route.getRateLimitBurst(), 0),
                Boolean.TRUE.equals(route.getCbEnabled()),
                valueOrDefault(route.getCbWindowSize(), 20),
                valueOrDefault(route.getCbMinCalls(), 10),
                valueOrDefault(route.getCbFailureRate(), 50),
                valueOrDefault(route.getCbOpenMs(), 10000),
                upstreamResponses,
                Boolean.TRUE.equals(route.getEnabled()),
                route.getCreatedAt(),
                route.getUpdatedAt());
    }

    private static String normalizeStripPrefix(String stripPrefix) {
        if (stripPrefix == null || stripPrefix.isBlank()) {
            return null;
        }
        String value = stripPrefix.trim();
        if (!value.startsWith("/")) {
            throw new IllegalArgumentException("stripPrefix must start with '/'");
        }
        while (value.length() > 1 && value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    private static void validateUpstreamUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("Upstream URL must not be blank");
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            boolean supportedScheme = "http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme);
            if (!supportedScheme || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new IllegalArgumentException("Invalid upstream URL: " + rawUrl);
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid upstream URL: " + rawUrl);
        }
    }

    private static int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }
}
