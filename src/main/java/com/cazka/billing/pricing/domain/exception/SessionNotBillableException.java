package com.cazka.billing.pricing.domain.exception;

import com.cazka.billing.tariff.domain.exception.BillingException;

public class SessionNotBillableException extends BillingException {

    public SessionNotBillableException(String message) {
        super("ERR_SESSION_NOT_BILLABLE", 422, message);
    }
}
