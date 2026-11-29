package com.cazka.billing.tariff.domain.exception;

public abstract class BillingException extends RuntimeException {

    private final String errorCode;
    private final int httpStatus;

    protected BillingException(String errorCode, int httpStatus, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
