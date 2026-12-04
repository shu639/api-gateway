package com.shu.gateway.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiKeyGeneratorTest {

    private final ApiKeyGenerator generator = new ApiKeyGenerator();

    @Test
    void generatesUniqueKeysWithPrefixAndHash() {
        ApiKeyGenerator.GeneratedKey first = generator.generate();
        ApiKeyGenerator.GeneratedKey second = generator.generate();

        assertThat(first.plaintext()).startsWith("gw_").hasSize(46);
        assertThat(first.prefix()).hasSize(12).isEqualTo(first.plaintext().substring(0, 12));
        assertThat(first.hash()).hasSize(64);
        assertThat(second.plaintext()).isNotEqualTo(first.plaintext());
        assertThat(ApiKeyGenerator.hash(first.plaintext())).isEqualTo(first.hash());
    }

    @Test
    void hashIsStable() {
        assertThat(ApiKeyGenerator.hash("gw_test-value"))
                .isEqualTo(ApiKeyGenerator.hash("gw_test-value"));
    }
}
