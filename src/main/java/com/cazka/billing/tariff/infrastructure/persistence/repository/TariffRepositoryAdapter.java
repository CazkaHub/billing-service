package com.cazka.billing.tariff.infrastructure.persistence.repository;

import com.cazka.billing.tariff.domain.model.Tariff;
import com.cazka.billing.tariff.domain.port.TariffRepository;
import com.cazka.billing.tariff.infrastructure.persistence.entity.TariffJpaEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
public class TariffRepositoryAdapter implements TariffRepository {

    private final SpringDataTariffRepository springDataRepository;

    public TariffRepositoryAdapter(SpringDataTariffRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Tariff save(Tariff tariff) {
        TariffJpaEntity entity = toEntity(tariff);
        return toDomain(springDataRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Tariff> findById(UUID id) {
        return springDataRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Tariff> findEffectiveAt(Instant timestamp) {
        List<TariffJpaEntity> matches =
                springDataRepository.findEffectiveAt(timestamp, PageRequest.of(0, 1));
        return matches.isEmpty() ? Optional.empty() : Optional.of(toDomain(matches.get(0)));
    }

    @Override
    public Optional<Tariff> findCurrentlyFlaggedActiveForUpdate() {
        return springDataRepository.findCurrentlyFlaggedActiveForUpdate().map(this::toDomain);
    }

    @Override
    public void closeTariff(UUID tariffId, Instant effectiveTo) {
        springDataRepository.closeTariff(tariffId, effectiveTo);
    }

    @Override
    public Page<Tariff> findHistory(int pageZeroBased, int limit) {
        return springDataRepository
                .findHistory(PageRequest.of(pageZeroBased, limit))
                .map(this::toDomain);
    }

    private TariffJpaEntity toEntity(Tariff tariff) {
        return new TariffJpaEntity(
                tariff.getId(),
                tariff.getName(),
                tariff.getBaseFeeRp(),
                tariff.getEnergyRateRpPerWh(),
                tariff.getRentalRateRpPerMinute(),
                tariff.getMinBalanceRequiredRp(),
                tariff.getPlnCostRpPerKwh(),
                tariff.isActive(),
                tariff.getEffectiveFrom(),
                tariff.getEffectiveTo(),
                tariff.getCreatedBy(),
                tariff.getCreatedAt());
    }

    private Tariff toDomain(TariffJpaEntity entity) {
        return new Tariff(
                entity.getId(),
                entity.getName(),
                entity.getBaseFeeRp(),
                entity.getEnergyRateRpPerWh(),
                entity.getRentalRateRpPerMinute(),
                entity.getMinBalanceRequiredRp(),
                entity.getPlnCostRpPerKwh(),
                entity.isActive(),
                entity.getEffectiveFrom(),
                entity.getEffectiveTo(),
                entity.getCreatedBy(),
                entity.getCreatedAt());
    }
}
