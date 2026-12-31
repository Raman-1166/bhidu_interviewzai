package com.mahak.bhidu.exception;

public class InterviewException extends RuntimeException {

    private final int status;
    private final String code;

    public InterviewException(int status, String code, String message) {
        super(message);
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
