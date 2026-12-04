package com.shu.gateway.proxy;

import java.net.URI;
import java.util.List;
import java.util.Map;

import com.shu.gateway.router.PathRewriter;
import com.shu.gateway.router.RouteDefinition;
import com.shu.gateway.router.Upstream;
import com.shu.gateway.server.RequestContext;
import io.netty.handler.codec.http.FullHttpRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProxyRequestFactory {

    private final PathRewriter pathRewriter;

    public ProxyRequest create(RequestContext context,
                               FullHttpRequest request,
                               RouteDefinition route,
                               Upstream upstream) {
        String url = pathRewriter.buildUpstreamUrl(
                upstream.url(), route.stripPrefix(), context.path(), context.query());
        Map<String, List<String>> headers = HeaderSanitizer.copyRequestHeaders(request.headers());
        headers.put("Host", List.of(authority(upstream.url())));
        headers.put("X-Forwarded-For", List.of(context.clientIp()));
        headers.put("X-Forwarded-Proto", List.of("http"));
        String originalHost = request.headers().get("Host");
        if (originalHost != null && !originalHost.isBlank()) {
            headers.put("X-Forwarded-Host", List.of(originalHost));
        }
        headers.put("X-Request-Id", List.of(context.traceId()));

        byte[] body = new byte[request.content().readableBytes()];
        request.content().getBytes(request.content().readerIndex(), body);

        return new ProxyRequest(context.method(), url, headers, body, route.timeoutMs());
    }

    public ProxyRequest withUpstream(ProxyRequest base,
                                     RouteDefinition route,
                                     Upstream upstream,
                                     RequestContext context) {
        String url = pathRewriter.buildUpstreamUrl(
                upstream.url(), route.stripPrefix(), context.path(), context.query());
        Map<String, List<String>> headers = new java.util.LinkedHashMap<>(base.headers());
        headers.put("Host", List.of(authority(upstream.url())));
        return new ProxyRequest(base.method(), url, headers, base.body(), base.timeoutMs());
    }

    private static String authority(String url) {
        try {
            String authority = URI.create(url).getRawAuthority();
            return authority == null ? "" : authority;
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
