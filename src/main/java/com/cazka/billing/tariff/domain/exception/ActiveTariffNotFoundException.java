package com.cazka.billing.tariff.domain.exception;

public class ActiveTariffNotFoundException extends BillingException {

    public ActiveTariffNotFoundException() {
        super("ERR_ACTIVE_TARIFF_NOT_FOUND", 404, "Belum ada tarif yang sedang aktif berlaku");
    }
}
