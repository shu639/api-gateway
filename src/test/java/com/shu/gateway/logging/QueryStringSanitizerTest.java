package com.shu.gateway.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QueryStringSanitizerTest {

    @Test
    void masksSensitiveValues() {
        assertThat(QueryStringSanitizer.sanitize("token=secret&x=1"))
                .isEqualTo("token=***&x=1");
        assertThat(QueryStringSanitizer.sanitize("password=abc&api_key=k"))
                .isEqualTo("password=***&api_key=***");
    }

    @Test
    void leavesNonSensitiveAndMalformedPartsUntouched() {
        assertThat(QueryStringSanitizer.sanitize("monkey=1&a=b=c&empty"))
                .isEqualTo("monkey=1&a=b=c&empty");
    }

    @Test
    void handlesNullAndBlank() {
        assertThat(QueryStringSanitizer.sanitize(null)).isNull();
        assertThat(QueryStringSanitizer.sanitize(" ")).isEqualTo(" ");
    }
}
