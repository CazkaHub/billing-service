package com.cazka.billing.tariff.domain.policy;

import com.cazka.billing.tariff.domain.exception.InvalidTariffValuesException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public class EffectiveDatePolicy {

    private final ZoneId businessZone;

    public EffectiveDatePolicy(ZoneId businessZone) {
        this.businessZone = businessZone;
    }

    public Instant resolveEffectiveFrom(LocalDate requestedDate, Instant now) {
        LocalDate today = now.atZone(businessZone).toLocalDate();
        LocalDate targetDate = requestedDate != null ? requestedDate : today;
        if (targetDate.isBefore(today)) {
            throw new InvalidTariffValuesException(
                    "effectiveDate tidak boleh lebih awal dari tanggal hari ini ("
                            + businessZone
                            + ")");
        }
        return targetDate.atStartOfDay(businessZone).toInstant();
    }

    public boolean isImmediateEffective(Instant effectiveFrom, Instant now) {
        return !effectiveFrom.isAfter(now);
    }
}
