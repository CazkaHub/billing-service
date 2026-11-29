package com.cazka.billing.integration.core.dto;

import java.time.Instant;
import java.util.UUID;

public class InternalActiveTariffResponse {

    private final UUID id;
    private final String name;
    private final long baseFeeRp;
    private final long energyRateRpPerWh;
    private final long rentalRateRpPerMinute;
    private final long minBalanceRequiredRp;
    private final long plnCostRpPerKwh;
    private final Instant effectiveFrom;

    public InternalActiveTariffResponse(
            UUID id,
            String name,
            long baseFeeRp,
            long energyRateRpPerWh,
            long rentalRateRpPerMinute,
            long minBalanceRequiredRp,
            long plnCostRpPerKwh,
            Instant effectiveFrom) {
        this.id = id;
        this.name = name;
        this.baseFeeRp = baseFeeRp;
        this.energyRateRpPerWh = energyRateRpPerWh;
        this.rentalRateRpPerMinute = rentalRateRpPerMinute;
        this.minBalanceRequiredRp = minBalanceRequiredRp;
        this.plnCostRpPerKwh = plnCostRpPerKwh;
        this.effectiveFrom = effectiveFrom;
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

    public Instant getEffectiveFrom() {
        return effectiveFrom;
    }
}
