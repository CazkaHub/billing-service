package com.cazka.billing.tariff.application;

import com.cazka.billing.tariff.domain.exception.ActiveTariffNotFoundException;
import com.cazka.billing.tariff.domain.model.Tariff;
import com.cazka.billing.tariff.domain.port.TariffRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetActiveTariffUseCase {

    private static final Logger log = LoggerFactory.getLogger(GetActiveTariffUseCase.class);
    private static final String OPERATION = "TARIFF_ACTIVE_LOOKUP";

    private final TariffRepository tariffRepository;
    private final Clock clock;

    public GetActiveTariffUseCase(TariffRepository tariffRepository, Clock clock) {
        this.tariffRepository = tariffRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<Tariff> findActiveOptional() {
        return tariffRepository.findEffectiveAt(clock.instant());
    }

    @Transactional(readOnly = true)
    public Tariff execute() {
        long startNanos = System.nanoTime();
        MDC.put("operation", OPERATION);
        try {
            Instant now = clock.instant();
            Tariff tariff =
                    tariffRepository
                            .findEffectiveAt(now)
                            .orElseThrow(ActiveTariffNotFoundException::new);

            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "SUCCESS");
            MDC.put("tariffId", tariff.getId().toString());
            log.info("Active tariff resolved");
            return tariff;
        } catch (ActiveTariffNotFoundException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "NOT_FOUND");
            MDC.put("errorCode", ex.getErrorCode());
            log.warn("No active tariff found");
            throw ex;
        } finally {
            MDC.remove("operation");
            MDC.remove("durationMs");
            MDC.remove("outcome");
            MDC.remove("errorCode");
            MDC.remove("tariffId");
        }
    }
}
