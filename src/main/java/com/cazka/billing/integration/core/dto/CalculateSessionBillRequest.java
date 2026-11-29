package com.cazka.billing.integration.core.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class CalculateSessionBillRequest {

    @NotNull(message = "sessionId wajib diisi")
    private UUID sessionId;

    @NotNull(message = "tariffId wajib diisi")
    private UUID tariffId;

    private String sessionStatus;

    @NotNull(message = "rentalStartedAt wajib diisi")
    private Instant rentalStartedAt;

    @NotNull(message = "endTime wajib diisi")
    private Instant endTime;

    private BigDecimal initialMeterWh;
    private BigDecimal finalMeterWh;
    private boolean meterValid = true;

    public CalculateSessionBillRequest() {}

    public UUID getSessionId() {
        return sessionId;
    }

    public void setSessionId(UUID sessionId) {
        this.sessionId = sessionId;
    }

    public UUID getTariffId() {
        return tariffId;
    }

    public void setTariffId(UUID tariffId) {
        this.tariffId = tariffId;
    }

    public String getSessionStatus() {
        return sessionStatus;
    }

    public void setSessionStatus(String sessionStatus) {
        this.sessionStatus = sessionStatus;
    }

    public Instant getRentalStartedAt() {
        return rentalStartedAt;
    }

    public void setRentalStartedAt(Instant rentalStartedAt) {
        this.rentalStartedAt = rentalStartedAt;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public void setEndTime(Instant endTime) {
        this.endTime = endTime;
    }

    public BigDecimal getInitialMeterWh() {
        return initialMeterWh;
    }

    public void setInitialMeterWh(BigDecimal initialMeterWh) {
        this.initialMeterWh = initialMeterWh;
    }

    public BigDecimal getFinalMeterWh() {
        return finalMeterWh;
    }

    public void setFinalMeterWh(BigDecimal finalMeterWh) {
        this.finalMeterWh = finalMeterWh;
    }

    public boolean isMeterValid() {
        return meterValid;
    }

    public void setMeterValid(boolean meterValid) {
        this.meterValid = meterValid;
    }
}
