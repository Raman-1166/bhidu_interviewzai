package com.mahak.bhidu.exception;

public class GeminiException extends RuntimeException {

    private final int status;
    private final String code;

    public GeminiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public GeminiException(int status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
