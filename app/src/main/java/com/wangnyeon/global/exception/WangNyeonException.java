package com.wangnyeon.global.exception;

public class WangNyeonException extends RuntimeException {
    private final ErrorCode errorCode;

    public WangNyeonException(ErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
    }

    public WangNyeonException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.message(), cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() { return errorCode; }
}