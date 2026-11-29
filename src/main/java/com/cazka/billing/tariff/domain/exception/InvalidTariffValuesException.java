package com.cazka.billing.tariff.domain.exception;

public class InvalidTariffValuesException extends BillingException {

    public InvalidTariffValuesException(String message) {
        super("ERR_INVALID_TARIFF_VALUES", 400, message);
    }
}
