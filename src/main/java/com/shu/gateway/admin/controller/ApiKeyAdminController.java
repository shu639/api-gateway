package com.shu.gateway.admin.controller;

import java.util.List;

import com.shu.gateway.admin.dto.ApiKeyCreateResponse;
import com.shu.gateway.admin.dto.ApiKeyRequest;
import com.shu.gateway.admin.dto.ApiKeyResponse;
import com.shu.gateway.admin.service.ApiKeyAdminService;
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
@RequestMapping("/admin/api/keys")
@RequiredArgsConstructor
public class ApiKeyAdminController {

    private final ApiKeyAdminService apiKeyAdminService;

    @GetMapping
    public ApiResponse<List<ApiKeyResponse>> list() {
        return ApiResponse.ok(apiKeyAdminService.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<ApiKeyResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(apiKeyAdminService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ApiKeyCreateResponse> create(@Valid @RequestBody ApiKeyRequest request) {
        return ApiResponse.ok(apiKeyAdminService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<ApiKeyResponse> update(@PathVariable Long id,
                                              @Valid @RequestBody ApiKeyRequest request) {
        return ApiResponse.ok(apiKeyAdminService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        apiKeyAdminService.delete(id);
        return ApiResponse.ok();
    }

    @PatchMapping("/{id}/enabled")
    public ApiResponse<ApiKeyResponse> setEnabled(@PathVariable Long id,
                                                  @RequestParam boolean enabled) {
        return ApiResponse.ok(apiKeyAdminService.setEnabled(id, enabled));
    }
}
