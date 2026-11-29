package com.cazka.billing.pricing.domain.service;

import com.cazka.billing.pricing.domain.exception.InvalidEnergyReadingException;
import com.cazka.billing.pricing.domain.exception.SessionNotBillableException;
import com.cazka.billing.pricing.domain.model.BillingBreakdown;
import com.cazka.billing.pricing.domain.model.SessionBillingInput;
import com.cazka.billing.tariff.domain.exception.InvalidTariffValuesException;
import com.cazka.billing.tariff.domain.model.Tariff;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

public class SessionBillCalculator {

    private static final BigDecimal WH_PER_KWH = BigDecimal.valueOf(1000L);

    public BillingBreakdown calculate(SessionBillingInput input, Tariff tariff) {
        validateBillableStatus(input.getSessionStatus());
        long rentalDurationSeconds = computeRentalDurationSeconds(input);
        long rentalMinutes = computeCeilingMinutes(rentalDurationSeconds);
        BigDecimal totalEnergyWh = computeValidatedEnergyDelta(input);

        long baseCostRp = tariff.getBaseFeeRp();
        long rentalCostRp =
                BigDecimal.valueOf(rentalMinutes)
                        .multiply(BigDecimal.valueOf(tariff.getRentalRateRpPerMinute()))
                        .longValueExact();

        // Energy is NOT rounded before multiplication; fractional Rupiah is rounded UP (CEILING)
        long energyCostRp =
                totalEnergyWh
                        .multiply(BigDecimal.valueOf(tariff.getEnergyRateRpPerWh()))
                        .setScale(0, RoundingMode.CEILING)
                        .longValueExact();

        long totalCostRp = Math.addExact(Math.addExact(baseCostRp, rentalCostRp), energyCostRp);

        long estimatedPlnCostRp =
                totalEnergyWh
                        .multiply(BigDecimal.valueOf(tariff.getPlnCostRpPerKwh()))
                        .divide(WH_PER_KWH, 0, RoundingMode.CEILING)
                        .longValueExact();

        return new BillingBreakdown(
                input.getSessionId(),
                tariff.getId(),
                rentalDurationSeconds,
                rentalMinutes,
                totalEnergyWh,
                baseCostRp,
                rentalCostRp,
                energyCostRp,
                totalCostRp,
                estimatedPlnCostRp);
    }

    private void validateBillableStatus(String sessionStatus) {
        if ("CANCELLED_TIMEOUT".equals(sessionStatus)
                || "FORCE_CLOSED_ADMIN".equals(sessionStatus)) {
            throw new SessionNotBillableException(
                    "Sesi dengan status " + sessionStatus + " dibebaskan dari seluruh biaya");
        }
    }

    private long computeRentalDurationSeconds(SessionBillingInput input) {
        if (input.getRentalStartedAt() == null || input.getEndTime() == null) {
            throw new InvalidTariffValuesException("rentalStartedAt dan endTime wajib diisi");
        }
        long seconds =
                Duration.between(input.getRentalStartedAt(), input.getEndTime()).getSeconds();
        if (seconds < 0) {
            throw new InvalidTariffValuesException(
                    "endTime tidak boleh lebih awal daripada rentalStartedAt");
        }
        return seconds;
    }

    private long computeCeilingMinutes(long durationSeconds) {
        if (durationSeconds == 0) {
            return 0L;
        }
        return Math.addExact(durationSeconds, 59L) / 60L;
    }

    private BigDecimal computeValidatedEnergyDelta(SessionBillingInput input) {
        if (!input.isMeterValid()) {
            throw new InvalidEnergyReadingException(
                    "Pembacaan meter energi tidak valid atau terdeteksi reset; perlu pemeriksaan manual");
        }
        if (input.getInitialMeterWh() == null || input.getFinalMeterWh() == null) {
            throw new InvalidEnergyReadingException(
                    "initialMeterWh dan finalMeterWh wajib tersedia; nilai kosong tidak boleh dianggap 0 Wh");
        }
        if (input.getInitialMeterWh().compareTo(BigDecimal.ZERO) < 0
                || input.getFinalMeterWh().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidEnergyReadingException("Nilai pembacaan meter tidak boleh negatif");
        }
        BigDecimal delta = input.getFinalMeterWh().subtract(input.getInitialMeterWh());
        if (delta.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidEnergyReadingException(
                    "finalMeterWh lebih kecil dari initialMeterWh; penagihan energi ditahan untuk pemeriksaan manual");
        }
        return delta;
    }
}
