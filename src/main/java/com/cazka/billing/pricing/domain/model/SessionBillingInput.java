package com.cazka.billing.pricing.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class SessionBillingInput {

    private final UUID sessionId;
    private final UUID tariffId;
    private final String sessionStatus;
    private final Instant rentalStartedAt;
    private final Instant endTime;
    private final BigDecimal initialMeterWh;
    private final BigDecimal finalMeterWh;
    private final boolean meterValid;

    public SessionBillingInput(
            UUID sessionId,
            UUID tariffId,
            String sessionStatus,
            Instant rentalStartedAt,
            Instant endTime,
            BigDecimal initialMeterWh,
            BigDecimal finalMeterWh,
            boolean meterValid) {
        this.sessionId = sessionId;
        this.tariffId = tariffId;
        this.sessionStatus = sessionStatus;
        this.rentalStartedAt = rentalStartedAt;
        this.endTime = endTime;
        this.initialMeterWh = initialMeterWh;
        this.finalMeterWh = finalMeterWh;
        this.meterValid = meterValid;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getTariffId() {
        return tariffId;
    }

    public String getSessionStatus() {
        return sessionStatus;
    }

    public Instant getRentalStartedAt() {
        return rentalStartedAt;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public BigDecimal getInitialMeterWh() {
        return initialMeterWh;
    }

    public BigDecimal getFinalMeterWh() {
        return finalMeterWh;
    }

    public boolean isMeterValid() {
        return meterValid;
    }
}
