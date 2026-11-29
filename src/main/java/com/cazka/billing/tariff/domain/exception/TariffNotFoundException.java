package com.cazka.billing.tariff.domain.exception;

public class TariffNotFoundException extends BillingException {

    public TariffNotFoundException() {
        super("ERR_TARIFF_NOT_FOUND", 404, "Konfigurasi tarif sesi tidak ditemukan");
    }
}
