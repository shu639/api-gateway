package com.shu.gateway.proxy;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record ProxyRequest(
        String method,
        String url,
        Map<String, List<String>> headers,
        byte[] body,
        int timeoutMs) {

    public ProxyRequest {
        headers = headers == null
                ? Map.of()
                : headers.entrySet().stream()
                        .collect(Collectors.toUnmodifiableMap(
                                Map.Entry::getKey,
                                entry -> List.copyOf(entry.getValue())));
        body = body == null ? new byte[0] : body.clone();
        if (timeoutMs <= 0) {
            timeoutMs = 3000;
        }
    }
}
