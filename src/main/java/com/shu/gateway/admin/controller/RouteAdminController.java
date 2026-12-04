package com.shu.gateway.admin.controller;

import java.util.List;

import com.shu.gateway.admin.dto.RouteRequest;
import com.shu.gateway.admin.dto.RouteResponse;
import com.shu.gateway.admin.service.RouteAdminService;
import com.shu.gateway.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/api/routes")
@RequiredArgsConstructor
public class RouteAdminController {

    private final RouteAdminService routeAdminService;

    @GetMapping
    public ApiResponse<List<RouteResponse>> list() {
        return ApiResponse.ok(routeAdminService.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<RouteResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(routeAdminService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RouteResponse> create(@Valid @RequestBody RouteRequest request) {
        return ApiResponse.ok(routeAdminService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<RouteResponse> update(@PathVariable Long id,
                                             @Valid @RequestBody RouteRequest request) {
        return ApiResponse.ok(routeAdminService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        routeAdminService.delete(id);
        return ApiResponse.ok();
    }

    @PatchMapping("/{id}/enabled")
    public ApiResponse<RouteResponse> setEnabled(@PathVariable Long id,
                                                 @RequestParam boolean enabled) {
        return ApiResponse.ok(routeAdminService.setEnabled(id, enabled));
    }
}
