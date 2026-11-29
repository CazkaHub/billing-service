package com.cazka.billing.integration.core.dto;

import java.math.BigDecimal;
import java.util.UUID;

public class CalculateSessionBillResponse {

    private final UUID sessionId;
    private final UUID tariffId;
    private final long rentalDurationSeconds;
    private final long rentalMinutes;
    private final BigDecimal totalEnergyWh;
    private final long baseCostRp;
    private final long rentalCostRp;
    private final long energyCostRp;
    private final long totalCostRp;
    private final long estimatedPlnCostRp;

    public CalculateSessionBillResponse(
            UUID sessionId,
            UUID tariffId,
            long rentalDurationSeconds,
            long rentalMinutes,
            BigDecimal totalEnergyWh,
            long baseCostRp,
            long rentalCostRp,
            long energyCostRp,
            long totalCostRp,
            long estimatedPlnCostRp) {
        this.sessionId = sessionId;
        this.tariffId = tariffId;
        this.rentalDurationSeconds = rentalDurationSeconds;
        this.rentalMinutes = rentalMinutes;
        this.totalEnergyWh = totalEnergyWh;
        this.baseCostRp = baseCostRp;
        this.rentalCostRp = rentalCostRp;
        this.energyCostRp = energyCostRp;
        this.totalCostRp = totalCostRp;
        this.estimatedPlnCostRp = estimatedPlnCostRp;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getTariffId() {
        return tariffId;
    }

    public long getRentalDurationSeconds() {
        return rentalDurationSeconds;
    }

    public long getRentalMinutes() {
        return rentalMinutes;
    }

    public BigDecimal getTotalEnergyWh() {
        return totalEnergyWh;
    }

    public long getBaseCostRp() {
        return baseCostRp;
    }

    public long getRentalCostRp() {
        return rentalCostRp;
    }

    public long getEnergyCostRp() {
        return energyCostRp;
    }

    public long getTotalCostRp() {
        return totalCostRp;
    }

    public long getEstimatedPlnCostRp() {
        return estimatedPlnCostRp;
    }
}
