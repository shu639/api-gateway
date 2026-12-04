package com.shu.gateway.logging;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class QueryStringSanitizer {

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "token",
            "access_token",
            "key",
            "api_key",
            "apikey",
            "secret",
            "password",
            "passwd",
            "authorization");

    private QueryStringSanitizer() {
    }

    public static String sanitize(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return rawQuery;
        }
        return Arrays.stream(rawQuery.split("&", -1))
                .map(QueryStringSanitizer::sanitizePart)
                .collect(Collectors.joining("&"));
    }

    private static String sanitizePart(String part) {
        int separator = part.indexOf('=');
        if (separator <= 0) {
            return part;
        }
        String key = part.substring(0, separator);
        if (SENSITIVE_KEYS.contains(key.toLowerCase(Locale.ROOT))) {
            return key + "=***";
        }
        return part;
    }
}
