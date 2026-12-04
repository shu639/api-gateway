package com.shu.gateway.admin.controller;

import java.time.Instant;

import com.shu.gateway.common.ApiResponse;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/api/system")
public class SystemInfoController {

    private final Environment environment;
    private final Instant startedAt = Instant.now();

    public SystemInfoController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/info")
    public ApiResponse<SystemInfo> info() {
        return ApiResponse.ok(new SystemInfo(
                environment.getProperty("spring.application.name", "api-gateway"),
                environment.getProperty("gateway.port", "8080"),
                environment.getProperty("server.port", "8081"),
                Runtime.version().toString(),
                startedAt));
    }

    public record SystemInfo(
            String name,
            String gatewayPort,
            String adminPort,
            String javaVersion,
            Instant startedAt) {
    }
}
