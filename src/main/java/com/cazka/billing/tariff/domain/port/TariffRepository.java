package com.cazka.billing.tariff.domain.port;

import com.cazka.billing.tariff.domain.model.Tariff;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;

public interface TariffRepository {

    Tariff save(Tariff tariff);

    Optional<Tariff> findById(UUID id);

    Optional<Tariff> findEffectiveAt(Instant timestamp);

    Optional<Tariff> findCurrentlyFlaggedActiveForUpdate();

    void closeTariff(UUID tariffId, Instant effectiveTo);

    Page<Tariff> findHistory(int pageZeroBased, int limit);
}
