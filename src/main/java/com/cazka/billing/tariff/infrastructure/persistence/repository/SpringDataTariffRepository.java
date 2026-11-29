package com.cazka.billing.tariff.infrastructure.persistence.repository;

import com.cazka.billing.tariff.infrastructure.persistence.entity.TariffJpaEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataTariffRepository extends JpaRepository<TariffJpaEntity, UUID> {

    @Query(
            "SELECT t FROM TariffJpaEntity t "
                    + "WHERE t.effectiveFrom <= :now AND (t.effectiveTo IS NULL OR t.effectiveTo > :now) "
                    + "ORDER BY t.effectiveFrom DESC, t.createdAt DESC")
    List<TariffJpaEntity> findEffectiveAt(@Param("now") Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TariffJpaEntity t WHERE t.active = true")
    Optional<TariffJpaEntity> findCurrentlyFlaggedActiveForUpdate();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "UPDATE TariffJpaEntity t SET t.active = false, t.effectiveTo = :effectiveTo "
                    + "WHERE t.id = :tariffId")
    int closeTariff(@Param("tariffId") UUID tariffId, @Param("effectiveTo") Instant effectiveTo);

    @Query("SELECT t FROM TariffJpaEntity t ORDER BY t.effectiveFrom DESC, t.createdAt DESC")
    Page<TariffJpaEntity> findHistory(Pageable pageable);
}
