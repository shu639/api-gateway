package com.shu.gateway.proxy;

import com.shu.gateway.common.ErrorCode;

public class UpstreamException extends RuntimeException {

    private final ErrorCode errorCode;
    private final boolean retryable;

    public UpstreamException(ErrorCode errorCode, boolean retryable, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
        this.retryable = retryable;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
