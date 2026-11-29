package com.cazka.billing.tariff.domain.model;

import com.cazka.billing.tariff.domain.exception.InvalidTariffValuesException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Tariff {

    private static final int MAX_NAME_LENGTH = 100;

    private final UUID id;
    private final String name;
    private final long baseFeeRp;
    private final long energyRateRpPerWh;
    private final long rentalRateRpPerMinute;
    private final long minBalanceRequiredRp;
    private final long plnCostRpPerKwh;
    private final boolean active;
    private final Instant effectiveFrom;
    private final Instant effectiveTo;
    private final UUID createdBy;
    private final Instant createdAt;

    public Tariff(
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
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (name == null || name.isBlank() || name.trim().length() > MAX_NAME_LENGTH) {
            throw new InvalidTariffValuesException(
                    "Nama tarif wajib diisi dan maksimal 100 karakter");
        }
        if (baseFeeRp < 0
                || energyRateRpPerWh < 0
                || rentalRateRpPerMinute < 0
                || minBalanceRequiredRp < 0
                || plnCostRpPerKwh < 0) {
            throw new InvalidTariffValuesException(
                    "Seluruh nilai nominal tarif tidak boleh negatif");
        }
        if (effectiveFrom == null) {
            throw new InvalidTariffValuesException("Waktu mulai berlaku tarif wajib diisi");
        }
        if (effectiveTo != null && !effectiveTo.isAfter(effectiveFrom)) {
            throw new InvalidTariffValuesException(
                    "effectiveTo harus lebih besar daripada effectiveFrom");
        }
        this.name = name.trim();
        this.baseFeeRp = baseFeeRp;
        this.energyRateRpPerWh = energyRateRpPerWh;
        this.rentalRateRpPerMinute = rentalRateRpPerMinute;
        this.minBalanceRequiredRp = minBalanceRequiredRp;
        this.plnCostRpPerKwh = plnCostRpPerKwh;
        this.active = active;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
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

    public boolean isEffectiveAt(Instant timestamp) {
        boolean started = !timestamp.isBefore(effectiveFrom);
        boolean notEnded = effectiveTo == null || timestamp.isBefore(effectiveTo);
        return started && notEnded;
    }
}
