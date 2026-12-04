package com.shu.gateway.router;

import org.springframework.stereotype.Component;

@Component
public class PathRewriter {

    public String buildUpstreamUrl(String baseUrl,
                                   String stripPrefix,
                                   String requestPath,
                                   String rawQuery) {
        String base = trimTrailingSlash(baseUrl);
        String path = requestPath == null || requestPath.isBlank() ? "/" : requestPath;

        if (stripPrefix != null && !stripPrefix.isBlank()) {
            String prefix = trimTrailingSlash(stripPrefix);
            if (!prefix.isEmpty()) {
                if (path.equals(prefix)) {
                    path = "/";
                } else if (path.startsWith(prefix + "/")) {
                    path = path.substring(prefix.length());
                }
            }
        }

        if (!path.startsWith("/")) {
            path = "/" + path;
        }

        String url = base + path;
        if (rawQuery != null && !rawQuery.isBlank()) {
            url = url + "?" + rawQuery;
        }
        return url;
    }

    private static String trimTrailingSlash(String value) {
        String result = value == null ? "" : value;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
