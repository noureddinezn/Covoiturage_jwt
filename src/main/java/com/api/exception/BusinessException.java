package com.api.exception;

public class BusinessException extends RuntimeException {
    private final String reason;

    public BusinessException(String message) {
        this("business_rule", message);
    }

    public BusinessException(String reason, String message) {
        super(message);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}