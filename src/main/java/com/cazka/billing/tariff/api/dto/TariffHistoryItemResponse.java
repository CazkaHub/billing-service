package com.cazka.billing.tariff.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public class TariffHistoryItemResponse {

    private final UUID id;
    private final String name;
    private final long baseFeeRp;
    private final long energyRateRpPerWh;
    private final long rentalRateRpPerMinute;
    private final long minBalanceRequiredRp;
    private final long plnCostRpPerKwh;
    private final boolean isActive;
    private final String status;
    private final Instant effectiveFrom;
    private final Instant effectiveTo;
    private final UUID createdBy;

    public TariffHistoryItemResponse(
            UUID id,
            String name,
            long baseFeeRp,
            long energyRateRpPerWh,
            long rentalRateRpPerMinute,
            long minBalanceRequiredRp,
            long plnCostRpPerKwh,
            boolean isActive,
            String status,
            Instant effectiveFrom,
            Instant effectiveTo,
            UUID createdBy) {
        this.id = id;
        this.name = name;
        this.baseFeeRp = baseFeeRp;
        this.energyRateRpPerWh = energyRateRpPerWh;
        this.rentalRateRpPerMinute = rentalRateRpPerMinute;
        this.minBalanceRequiredRp = minBalanceRequiredRp;
        this.plnCostRpPerKwh = plnCostRpPerKwh;
        this.isActive = isActive;
        this.status = status;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.createdBy = createdBy;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getBaseFeeRp() {
        return baseFeeRp;
    }

    public long getEnergyRateRpPerWh() {
        return energyRateRpPerWh;
    }

    public long getRentalRateRpPerMinute() {
        return rentalRateRpPerMinute;
    }

    public long getMinBalanceRequiredRp() {
        return minBalanceRequiredRp;
    }

    public long getPlnCostRpPerKwh() {
        return plnCostRpPerKwh;
    }

    @JsonProperty("isActive")
    public boolean isActive() {
        return isActive;
    }

    public String getStatus() {
        return status;
    }

    public Instant getEffectiveFrom() {
        return effectiveFrom;
    }

    public Instant getEffectiveTo() {
        return effectiveTo;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }
}
