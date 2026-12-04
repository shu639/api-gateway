package com.shu.gateway.persistence;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shu.gateway.persistence.entity.GatewayRoute;
import com.shu.gateway.persistence.entity.GatewayUpstream;
import com.shu.gateway.persistence.mapper.GatewayRouteMapper;
import com.shu.gateway.persistence.mapper.GatewayUpstreamMapper;
import com.shu.gateway.router.RouteDefinition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RouteRepository {

    private final GatewayRouteMapper routeMapper;
    private final GatewayUpstreamMapper upstreamMapper;
    private final RouteConverter converter;

    public List<RouteDefinition> findAllDefinitions() {
        List<GatewayRoute> routes = routeMapper.selectList(
                Wrappers.<GatewayRoute>lambdaQuery().orderByAsc(GatewayRoute::getId));
        if (routes.isEmpty()) {
            return List.of();
        }

        List<Long> routeIds = routes.stream().map(GatewayRoute::getId).toList();
        List<GatewayUpstream> upstreams = upstreamMapper.selectList(
                Wrappers.<GatewayUpstream>lambdaQuery()
                        .in(GatewayUpstream::getRouteId, routeIds)
                        .orderByAsc(GatewayUpstream::getId));

        Map<Long, List<GatewayUpstream>> byRouteId = upstreams.stream()
                .collect(Collectors.groupingBy(GatewayUpstream::getRouteId));

        return routes.stream()
                .map(route -> converter.toDefinition(
                        route, byRouteId.getOrDefault(route.getId(), List.of())))
                .toList();
    }
}
