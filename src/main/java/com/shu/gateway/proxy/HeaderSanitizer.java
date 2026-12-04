package com.shu.gateway.proxy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import io.netty.handler.codec.http.HttpHeaders;

public final class HeaderSanitizer {

    private static final Set<String> HOP_BY_HOP = Set.of(
            "connection",
            "keep-alive",
            "proxy-authenticate",
            "proxy-authorization",
            "te",
            "trailer",
            "transfer-encoding",
            "upgrade");

    private static final Set<String> SENSITIVE_REQUEST_HEADERS = Set.of("x-api-key");

    private HeaderSanitizer() {
    }

    public static Map<String, List<String>> copyRequestHeaders(HttpHeaders source) {
        Set<String> connectionTokens = connectionTokens(source.getAll("Connection"));
        Map<String, List<String>> result = new LinkedHashMap<>();

        source.forEach(entry -> {
            String name = entry.getKey();
            String lowerName = name.toLowerCase(Locale.ROOT);
            if (isHopByHop(lowerName)
                    || SENSITIVE_REQUEST_HEADERS.contains(lowerName)
                    || connectionTokens.contains(lowerName)
                    || "host".equals(lowerName)
                    || "content-length".equals(lowerName)
                    || "expect".equals(lowerName)) {
                return;
            }
            result.computeIfAbsent(name, key -> new ArrayList<>()).add(entry.getValue());
        });
        return result;
    }

    public static Map<String, List<String>> sanitizeResponseHeaders(Map<String, List<String>> source) {
        Set<String> connectionTokens = connectionTokens(source.getOrDefault("Connection", List.of()));
        Map<String, List<String>> result = new LinkedHashMap<>();

        source.forEach((name, values) -> {
            String lowerName = name.toLowerCase(Locale.ROOT);
            if (isHopByHop(lowerName)
                    || connectionTokens.contains(lowerName)
                    || "content-length".equals(lowerName)) {
                return;
            }
            result.put(name, List.copyOf(values));
        });
        return result;
    }

    public static boolean isHopByHop(String name) {
        return name != null && HOP_BY_HOP.contains(name.toLowerCase(Locale.ROOT));
    }

    private static Set<String> connectionTokens(List<String> connectionValues) {
        Set<String> tokens = new HashSet<>();
        for (String value : connectionValues) {
            Arrays.stream(value.split(","))
                    .map(String::trim)
                    .filter(token -> !token.isEmpty())
                    .map(token -> token.toLowerCase(Locale.ROOT))
                    .forEach(tokens::add);
        }
        return tokens;
    }
}
