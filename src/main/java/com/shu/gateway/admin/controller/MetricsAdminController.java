package com.shu.gateway.admin.controller;

import java.util.List;

import com.shu.gateway.admin.dto.MetricsHistoryResponse;
import com.shu.gateway.admin.dto.MetricsOverviewResponse;
import com.shu.gateway.admin.dto.RouteMetricsResponse;
import com.shu.gateway.admin.service.MetricsQueryService;
import com.shu.gateway.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/api/metrics")
@RequiredArgsConstructor
public class MetricsAdminController {

    private final MetricsQueryService metricsQueryService;

    @GetMapping("/overview")
    public ApiResponse<MetricsOverviewResponse> overview() {
        return ApiResponse.ok(metricsQueryService.overview());
    }

    @GetMapping("/routes")
    public ApiResponse<List<RouteMetricsResponse>> routes() {
        return ApiResponse.ok(metricsQueryService.routes());
    }

    @GetMapping("/history")
    public ApiResponse<List<MetricsHistoryResponse>> history(
            @RequestParam(defaultValue = "0") Long routeId,
            @RequestParam(defaultValue = "60") int minutes) {
        return ApiResponse.ok(metricsQueryService.history(routeId, minutes));
    }
}
