package com.shu.gateway.auth;

import com.shu.gateway.common.ErrorCode;

public record AuthResult(
        boolean authenticated,
        ApiKeyPrincipal principal,
        ErrorCode errorCode) {

    public static AuthResult success(ApiKeyPrincipal principal) {
        return new AuthResult(true, principal, null);
    }

    public static AuthResult failure(ErrorCode errorCode) {
        return new AuthResult(false, null, errorCode);
    }
}
