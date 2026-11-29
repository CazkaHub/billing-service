package com.cazka.billing.tariff.application;

import com.cazka.billing.config.BillingProperties;
import com.cazka.billing.tariff.domain.exception.InvalidTariffValuesException;
import com.cazka.billing.tariff.domain.model.Tariff;
import com.cazka.billing.tariff.domain.port.TariffRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetTariffHistoryUseCase {

    private static final Logger log = LoggerFactory.getLogger(GetTariffHistoryUseCase.class);
    private static final String OPERATION = "TARIFF_HISTORY_QUERY";

    private final TariffRepository tariffRepository;
    private final BillingProperties billingProperties;

    public GetTariffHistoryUseCase(
            TariffRepository tariffRepository, BillingProperties billingProperties) {
        this.tariffRepository = tariffRepository;
        this.billingProperties = billingProperties;
    }

    @Transactional(readOnly = true)
    public Page<Tariff> execute(Integer page, Integer limit) {
        long startNanos = System.nanoTime();
        MDC.put("operation", OPERATION);
        try {
            int resolvedPage = page != null ? page : 1;
            int resolvedLimit =
                    limit != null ? limit : billingProperties.getBilling().getDefaultPageSize();
            int maxPageSize = billingProperties.getBilling().getMaxPageSize();

            if (resolvedPage < 1 || resolvedLimit < 1 || resolvedLimit > maxPageSize) {
                throw new InvalidTariffValuesException(
                        "Parameter page minimal 1 dan limit antara 1 sampai " + maxPageSize);
            }

            Page<Tariff> history = tariffRepository.findHistory(resolvedPage - 1, resolvedLimit);

            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "SUCCESS");
            log.info("Tariff history retrieved");
            return history;
        } catch (InvalidTariffValuesException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("durationMs", String.valueOf(durationMs));
            MDC.put("outcome", "REJECTED");
            MDC.put("errorCode", ex.getErrorCode());
            log.warn("Invalid tariff history query parameters");
            throw ex;
        } finally {
            MDC.remove("operation");
            MDC.remove("durationMs");
            MDC.remove("outcome");
            MDC.remove("errorCode");
        }
    }
}
