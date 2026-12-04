package com.shu.gateway.common;

import java.util.UUID;
import java.util.regex.Pattern;

public final class RequestIds {

    private static final Pattern VALID_TRACE_ID = Pattern.compile("^[A-Za-z0-9_-]{8,64}$");

    private RequestIds() {
    }

    public static String resolve(String candidate) {
        if (candidate != null && VALID_TRACE_ID.matcher(candidate).matches()) {
            return candidate;
        }
        return generate();
    }

    public static String generate() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
