package com.shu.gateway.router;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PathRewriterTest {

    private final PathRewriter rewriter = new PathRewriter();

    @Test
    void stripsPrefixAndKeepsQuery() {
        assertThat(rewriter.buildUpstreamUrl(
                "http://127.0.0.1:8081", "/api", "/api/users", "page=1"))
                .isEqualTo("http://127.0.0.1:8081/users?page=1");
    }

    @Test
    void keepsUpstreamBasePath() {
        assertThat(rewriter.buildUpstreamUrl(
                "http://127.0.0.1:8081/demo/", "/api", "/api/echo", null))
                .isEqualTo("http://127.0.0.1:8081/demo/echo");
    }

    @Test
    void doesNotStripPartialSegment() {
        assertThat(rewriter.buildUpstreamUrl(
                "http://127.0.0.1:8081", "/api", "/apix/users", null))
                .isEqualTo("http://127.0.0.1:8081/apix/users");
    }

    @Test
    void mapsExactPrefixToUpstreamRoot() {
        assertThat(rewriter.buildUpstreamUrl(
                "http://127.0.0.1:8081", "/api", "/api", null))
                .isEqualTo("http://127.0.0.1:8081/");
    }

    @Test
    void preservesPathWithoutPrefix() {
        assertThat(rewriter.buildUpstreamUrl(
                "http://127.0.0.1:8081", null, "/health", ""))
                .isEqualTo("http://127.0.0.1:8081/health");
    }

    @Test
    void handlesTrailingSlashOnBaseUrl() {
        assertThat(rewriter.buildUpstreamUrl(
                "http://127.0.0.1:8081/", null, "/users", null))
                .isEqualTo("http://127.0.0.1:8081/users");
    }
}
