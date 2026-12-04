package com.shu.gateway.admin.controller;

import java.time.LocalDateTime;

import com.shu.gateway.admin.dto.AccessLogResponse;
import com.shu.gateway.admin.dto.PageResponse;
import com.shu.gateway.admin.service.AccessLogQueryService;
import com.shu.gateway.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/api/logs")
@RequiredArgsConstructor
public class AccessLogAdminController {

    private final AccessLogQueryService accessLogQueryService;

    @GetMapping
    public ApiResponse<PageResponse<AccessLogResponse>> query(
            @RequestParam(required = false) Long routeId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Long apiKeyId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(accessLogQueryService.query(
                routeId, status, apiKeyId, from, to, page, size));
    }
}
