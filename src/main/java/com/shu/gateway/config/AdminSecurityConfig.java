package com.shu.gateway.config;

import java.util.List;

import com.shu.gateway.admin.filter.AdminAuthFilter;
import com.shu.gateway.admin.filter.TraceIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Slf4j
@Configuration
public class AdminSecurityConfig {

    private static final String DEFAULT_ADMIN_TOKEN = "admin-secret";

    @Bean
    public FilterRegistrationBean<TraceIdFilter> traceIdFilter() {
        FilterRegistrationBean<TraceIdFilter> registration =
                new FilterRegistrationBean<>(new TraceIdFilter());
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<AdminAuthFilter> adminAuthFilter(GatewayProperties properties) {
        FilterRegistrationBean<AdminAuthFilter> registration =
                new FilterRegistrationBean<>(new AdminAuthFilter(properties));
        registration.addUrlPatterns("/admin/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    @Bean
    public ApplicationRunner adminTokenWarning(GatewayProperties properties) {
        return args -> {
            String token = properties.getAdmin().getToken();
            if (token == null || token.isBlank()) {
                log.error("Gateway admin token is empty; all admin API requests will be rejected");
            } else if (DEFAULT_ADMIN_TOKEN.equals(token)) {
                log.warn("Gateway admin token is using the development default; set GW_ADMIN_TOKEN in production");
            }
        };
    }
}
