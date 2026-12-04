package com.shu.gateway.auth;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

@Component
public class ApiKeyGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int KEY_BYTES = 32;
    private static final int PREFIX_LENGTH = 12;

    public GeneratedKey generate() {
        byte[] bytes = new byte[KEY_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        String plaintext = "gw_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String prefix = plaintext.substring(0, Math.min(PREFIX_LENGTH, plaintext.length()));
        return new GeneratedKey(plaintext, hash(plaintext), prefix);
    }

    public static String hash(String plaintext) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    public record GeneratedKey(String plaintext, String hash, String prefix) {
    }
}
