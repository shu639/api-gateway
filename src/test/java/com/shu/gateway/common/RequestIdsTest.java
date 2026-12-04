package com.shu.gateway.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequestIdsTest {

    @Test
    void keepsValidTraceId() {
        assertThat(RequestIds.resolve("trace-12345678")).isEqualTo("trace-12345678");
    }

    @Test
    void generatesWhenCandidateIsMissingOrInvalid() {
        assertThat(RequestIds.resolve(null)).hasSize(32);
        assertThat(RequestIds.resolve("short")).hasSize(32);
        assertThat(RequestIds.resolve("bad id with spaces")).hasSize(32);
    }

    @Test
    void generatedIdsAreUnique() {
        assertThat(RequestIds.generate()).isNotEqualTo(RequestIds.generate());
    }
}
