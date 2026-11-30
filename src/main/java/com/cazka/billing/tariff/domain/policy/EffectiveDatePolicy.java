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
        return resolveEffectiveFrom(requestedDate, now, true);
    }

    public Instant resolveEffectiveFrom(
            LocalDate requestedDate, Instant now, boolean hasActiveTariff) {
        LocalDate today = now.atZone(businessZone).toLocalDate();
        if (hasActiveTariff) {
            LocalDate tomorrow = today.plusDays(1);
            LocalDate targetDate = requestedDate != null ? requestedDate : tomorrow;
            if (targetDate.isBefore(tomorrow)) {
                throw new InvalidTariffValuesException(
                        "Perubahan tarif wajib berlaku mulai besok 00:00 ("
                                + businessZone
                                + ") atau tanggal setelahnya");
            }
            return targetDate.atStartOfDay(businessZone).toInstant();
        }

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

    public boolean isIncoming(Instant effectiveFrom, Instant now) {
        return effectiveFrom.isAfter(now);
    }
}
