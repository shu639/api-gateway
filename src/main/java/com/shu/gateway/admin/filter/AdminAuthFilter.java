package com.shu.gateway.admin.filter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import com.shu.gateway.common.ApiResponse;
import com.shu.gateway.common.JsonUtils;
import com.shu.gateway.config.GatewayProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

public class AdminAuthFilter extends OncePerRequestFilter {

    private static final String TOKEN_HEADER = "X-Admin-Token";

    private final GatewayProperties properties;

    public AdminAuthFilter(GatewayProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String expected = properties.getAdmin().getToken();
        String actual = request.getHeader(TOKEN_HEADER);
        if (expected != null && !expected.isBlank() && actual != null
                && MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        actual.getBytes(StandardCharsets.UTF_8))) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json; charset=UTF-8");
        ApiResponse<Void> body = ApiResponse.error("ADMIN_UNAUTHORIZED", "Invalid admin token");
        response.getWriter().write(new String(JsonUtils.toBytes(body), StandardCharsets.UTF_8));
    }
}
