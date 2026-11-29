package com.cazka.billing.tariff.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tariff_configs")
public class TariffJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, updatable = false, length = 100)
    private String name;

    @Column(name = "base_fee_rp", nullable = false, updatable = false)
    private long baseFeeRp;

    @Column(name = "energy_rate_rp_per_wh", nullable = false, updatable = false)
    private long energyRateRpPerWh;

    @Column(name = "rental_rate_rp_per_minute", nullable = false, updatable = false)
    private long rentalRateRpPerMinute;

    @Column(name = "min_balance_required_rp", nullable = false, updatable = false)
    private long minBalanceRequiredRp;

    @Column(name = "pln_cost_rp_per_kwh", nullable = false, updatable = false)
    private long plnCostRpPerKwh;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_to")
    private Instant effectiveTo;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TariffJpaEntity() {}

    public TariffJpaEntity(
            UUID id,
            String name,
            long baseFeeRp,
            long energyRateRpPerWh,
            long rentalRateRpPerMinute,
            long minBalanceRequiredRp,
            long plnCostRpPerKwh,
            boolean active,
            Instant effectiveFrom,
            Instant effectiveTo,
            UUID createdBy,
            Instant createdAt) {
        this.id = id;
        this.name = name;
        this.baseFeeRp = baseFeeRp;
        this.energyRateRpPerWh = energyRateRpPerWh;
        this.rentalRateRpPerMinute = rentalRateRpPerMinute;
        this.minBalanceRequiredRp = minBalanceRequiredRp;
        this.plnCostRpPerKwh = plnCostRpPerKwh;
        this.active = active;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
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

    public boolean isActive() {
        return active;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
