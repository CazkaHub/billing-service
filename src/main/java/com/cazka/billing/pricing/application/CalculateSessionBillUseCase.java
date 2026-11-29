package com.cazka.billing.pricing.application;

import com.cazka.billing.pricing.domain.model.BillingBreakdown;
import com.cazka.billing.pricing.domain.model.SessionBillingInput;
import com.cazka.billing.pricing.domain.service.SessionBillCalculator;
import com.cazka.billing.tariff.domain.exception.BillingException;
import com.cazka.billing.tariff.domain.exception.TariffNotFoundException;
import com.cazka.billing.tariff.domain.model.Tariff;
import com.cazka.billing.tariff.domain.port.TariffRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CalculateSessionBillUseCase {

    private static final Logger log = LoggerFactory.getLogger(CalculateSessionBillUseCase.class);
    private static final String OPERATION = "SESSION_BILL_CALCULATION";

    private final TariffRepository tariffRepository;
    private final SessionBillCalculator calculator;

    public CalculateSessionBillUseCase(
            TariffRepository tariffRepository, SessionBillCalculator calculator) {
        this.tariffRepository = tariffRepository;
        this.calculator = calculator;
    }

    @Transactional(readOnly = true)
    public BillingBreakdown execute(SessionBillingInput input) {
        long startNanos = System.nanoTime();
        MDC.put("operation", OPERATION);
        if (input.getSessionId() != null) {
            MDC.put("sessionId", input.getSessionId().toString());
        }
        if (input.getTariffId() != null) {
            MDC.put("tariffId", input.getTariffId().toString());
        }
        try {
            if (input.getTariffId() == null) {
                throw new TariffNotFoundException();
            }
            Tariff snapshotTariff =
                    tariffRepository
                            .findById(input.getTariffId())
                            .orElseThrow(TariffNotFoundException::new);

            BillingBreakdown breakdown = calculator.calculate(input, snapshotTariff);

            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "SUCCESS");
            log.info("Session bill calculated");
            return breakdown;
        } catch (BillingException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "REJECTED");
            MDC.put("errorCode", ex.getErrorCode());
            log.warn("Session bill calculation rejected");
            throw ex;
        } finally {
            MDC.remove("operation");
            MDC.remove("durationMs");
            MDC.remove("outcome");
            MDC.remove("errorCode");
            MDC.remove("sessionId");
            MDC.remove("tariffId");
        }
    }
}
