package com.cazka.billing.pricing.domain.exception;

import com.cazka.billing.tariff.domain.exception.BillingException;

public class InvalidEnergyReadingException extends BillingException {

    public InvalidEnergyReadingException(String message) {
        super("ERR_INVALID_ENERGY_READING", 422, message);
    }
}
