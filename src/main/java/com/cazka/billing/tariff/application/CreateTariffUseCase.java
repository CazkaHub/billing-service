package com.cazka.billing.tariff.application;

import com.cazka.billing.tariff.domain.model.Tariff;
import com.cazka.billing.tariff.domain.policy.EffectiveDatePolicy;
import com.cazka.billing.tariff.domain.port.TariffRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateTariffUseCase {

    private static final Logger log = LoggerFactory.getLogger(CreateTariffUseCase.class);
    private static final String OPERATION = "TARIFF_CREATE";

    private final TariffRepository tariffRepository;
    private final EffectiveDatePolicy effectiveDatePolicy;
    private final Clock clock;

    public CreateTariffUseCase(
            TariffRepository tariffRepository,
            EffectiveDatePolicy effectiveDatePolicy,
            Clock clock) {
        this.tariffRepository = tariffRepository;
        this.effectiveDatePolicy = effectiveDatePolicy;
        this.clock = clock;
    }

    @Transactional
    public Tariff execute(
            String name,
            long baseFeeRp,
            long energyRateRpPerWh,
            long rentalRateRpPerMinute,
            long minBalanceRequiredRp,
            long plnCostRpPerKwh,
            LocalDate effectiveDate,
            UUID createdBy) {
        long startNanos = System.nanoTime();
        MDC.put("operation", OPERATION);
        MDC.put("userId", createdBy.toString());
        try {
            Instant now = clock.instant();
            boolean hasActiveTariff = tariffRepository.findEffectiveAt(now).isPresent();
            Instant effectiveFrom =
                    effectiveDatePolicy.resolveEffectiveFrom(effectiveDate, now, hasActiveTariff);
            boolean immediateActive = effectiveDatePolicy.isImmediateEffective(effectiveFrom, now);

            if (immediateActive) {
                Optional<Tariff> currentActive =
                        tariffRepository.findCurrentlyFlaggedActiveForUpdate();
                if (currentActive.isPresent()) {
                    Tariff existing = currentActive.get();
                    Instant closeTimestamp =
                            now.isAfter(existing.getEffectiveFrom())
                                    ? now
                                    : existing.getEffectiveFrom().plusSeconds(1);
                    tariffRepository.closeTariff(existing.getId(), closeTimestamp);
                }
            }

            Tariff newTariff =
                    new Tariff(
                            UUID.randomUUID(),
                            name,
                            baseFeeRp,
                            energyRateRpPerWh,
                            rentalRateRpPerMinute,
                            minBalanceRequiredRp,
                            plnCostRpPerKwh,
                            immediateActive,
                            effectiveFrom,
                            null,
                            createdBy,
                            now);
            Tariff saved = tariffRepository.save(newTariff);

            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "SUCCESS");
            MDC.put("tariffId", saved.getId().toString());
            log.info("New global tariff created");
            return saved;
        } finally {
            MDC.remove("operation");
            MDC.remove("durationMs");
            MDC.remove("outcome");
            MDC.remove("errorCode");
            MDC.remove("userId");
            MDC.remove("tariffId");
        }
    }
}
