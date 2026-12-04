package com.shu.gateway.admin.controller;

import java.util.Map;

import com.shu.gateway.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/api/auth")
public class AdminAuthController {

    @GetMapping("/verify")
    public ApiResponse<Map<String, Boolean>> verify() {
        return ApiResponse.ok(Map.of("authenticated", true));
    }
}
