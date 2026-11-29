package com.cazka.billing.pricing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cazka.billing.pricing.domain.exception.InvalidEnergyReadingException;
import com.cazka.billing.pricing.domain.exception.SessionNotBillableException;
import com.cazka.billing.pricing.domain.model.BillingBreakdown;
import com.cazka.billing.pricing.domain.model.SessionBillingInput;
import com.cazka.billing.pricing.domain.service.SessionBillCalculator;
import com.cazka.billing.tariff.domain.exception.InvalidTariffValuesException;
import com.cazka.billing.tariff.domain.model.Tariff;
import com.cazka.billing.tariff.domain.policy.EffectiveDatePolicy;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionBillCalculatorTest {

    private static final Instant T0 = Instant.parse("2026-11-29T10:00:00Z");
    private final SessionBillCalculator calculator = new SessionBillCalculator();

    private Tariff sampleTariff(long baseFee, long energyRate, long rentalRate, long plnPerKwh) {
        return new Tariff(
                UUID.randomUUID(),
                "Test Tariff",
                baseFee,
                energyRate,
                rentalRate,
                5000L,
                plnPerKwh,
                true,
                T0.minusSeconds(3600),
                null,
                UUID.randomUUID(),
                T0.minusSeconds(3600));
    }

    @Test
    void rentalDurationBoundaryRoundingShouldFollowCeilingMinutes() {
        Tariff tariff = sampleTariff(0L, 10L, 100L, 1500L);

        // 0s -> 0 min
        BillingBreakdown r0 =
                calculator.calculate(
                        new SessionBillingInput(
                                UUID.randomUUID(),
                                tariff.getId(),
                                "ACTIVE",
                                T0,
                                T0,
                                BigDecimal.TEN,
                                BigDecimal.TEN,
                                true),
                        tariff);
        assertThat(r0.getRentalMinutes()).isEqualTo(0L);
        assertThat(r0.getRentalCostRp()).isEqualTo(0L);
        assertThat(r0.getBaseCostRp()).isEqualTo(0L);
        assertThat(r0.getEnergyCostRp()).isEqualTo(0L);
        assertThat(r0.getTotalCostRp()).isEqualTo(0L);

        // 1s -> 1 min
        BillingBreakdown r1 =
                calculator.calculate(
                        new SessionBillingInput(
                                UUID.randomUUID(),
                                tariff.getId(),
                                "ACTIVE",
                                T0,
                                T0.plusSeconds(1),
                                BigDecimal.TEN,
                                BigDecimal.TEN,
                                true),
                        tariff);
        assertThat(r1.getRentalMinutes()).isEqualTo(1L);
        assertThat(r1.getRentalCostRp()).isEqualTo(100L);

        // 60s -> 1 min
        BillingBreakdown r60 =
                calculator.calculate(
                        new SessionBillingInput(
                                UUID.randomUUID(),
                                tariff.getId(),
                                "ACTIVE",
                                T0,
                                T0.plusSeconds(60),
                                BigDecimal.TEN,
                                BigDecimal.TEN,
                                true),
                        tariff);
        assertThat(r60.getRentalMinutes()).isEqualTo(1L);

        // 61s -> 2 min
        BillingBreakdown r61 =
                calculator.calculate(
                        new SessionBillingInput(
                                UUID.randomUUID(),
                                tariff.getId(),
                                "ACTIVE",
                                T0,
                                T0.plusSeconds(61),
                                BigDecimal.TEN,
                                BigDecimal.TEN,
                                true),
                        tariff);
        assertThat(r61.getRentalMinutes()).isEqualTo(2L);
        assertThat(r61.getRentalCostRp()).isEqualTo(200L);
    }

    @Test
    void energyCostShouldNotRoundEnergyFirstAndShouldCeilingFractionalRupiah() {
        Tariff tariff = sampleTariff(1000L, 3L, 50L, 1445L);
        // Delta = 10.25 Wh * 3 Rp/Wh = 30.75 Rp -> CEILING = 31 Rp
        // Rental = 125s -> 3 min * 50 = 150 Rp
        // Total = 1000 + 150 + 31 = 1181 Rp
        BillingBreakdown result =
                calculator.calculate(
                        new SessionBillingInput(
                                UUID.randomUUID(),
                                tariff.getId(),
                                "ACTIVE",
                                T0,
                                T0.plusSeconds(125),
                                new BigDecimal("100.00"),
                                new BigDecimal("110.25"),
                                true),
                        tariff);

        assertThat(result.getTotalEnergyWh()).isEqualByComparingTo("10.25");
        assertThat(result.getEnergyCostRp()).isEqualTo(31L);
        assertThat(result.getRentalMinutes()).isEqualTo(3L);
        assertThat(result.getRentalCostRp()).isEqualTo(150L);
        assertThat(result.getBaseCostRp()).isEqualTo(1000L);
        assertThat(result.getTotalCostRp()).isEqualTo(1181L);
        // 10.25 Wh * 1445 / 1000 = 14.81125 -> CEILING = 15 Rp
        assertThat(result.getEstimatedPlnCostRp()).isEqualTo(15L);
    }

    @Test
    void invalidEnergyReadingsShouldRejectWithoutGuessingZero() {
        Tariff tariff = sampleTariff(1000L, 5L, 50L, 1445L);

        // final < initial
        assertThatThrownBy(() ->
                        calculator.calculate(
                                new SessionBillingInput(
                                        UUID.randomUUID(),
                                        tariff.getId(),
                                        "ACTIVE",
                                        T0,
                                        T0.plusSeconds(60),
                                        new BigDecimal("50.00"),
                                        new BigDecimal("49.00"),
                                        true),
                                tariff))
                .isInstanceOf(InvalidEnergyReadingException.class);

        // null initial
        assertThatThrownBy(() ->
                        calculator.calculate(
                                new SessionBillingInput(
                                        UUID.randomUUID(),
                                        tariff.getId(),
                                        "ACTIVE",
                                        T0,
                                        T0.plusSeconds(60),
                                        null,
                                        new BigDecimal("49.00"),
                                        true),
                                tariff))
                .isInstanceOf(InvalidEnergyReadingException.class);

        // null final
        assertThatThrownBy(() ->
                        calculator.calculate(
                                new SessionBillingInput(
                                        UUID.randomUUID(),
                                        tariff.getId(),
                                        "ACTIVE",
                                        T0,
                                        T0.plusSeconds(60),
                                        new BigDecimal("49.00"),
                                        null,
                                        true),
                                tariff))
                .isInstanceOf(InvalidEnergyReadingException.class);

        // meterValid = false
        assertThatThrownBy(() ->
                        calculator.calculate(
                                new SessionBillingInput(
                                        UUID.randomUUID(),
                                        tariff.getId(),
                                        "ACTIVE",
                                        T0,
                                        T0.plusSeconds(60),
                                        new BigDecimal("10.00"),
                                        new BigDecimal("20.00"),
                                        false),
                                tariff))
                .isInstanceOf(InvalidEnergyReadingException.class);
    }

    @Test
    void cancelledTimeoutAndForceClosedAdminShouldBeRejectedAsNotBillable() {
        Tariff tariff = sampleTariff(1000L, 5L, 50L, 1445L);

        assertThatThrownBy(() ->
                        calculator.calculate(
                                new SessionBillingInput(
                                        UUID.randomUUID(),
                                        tariff.getId(),
                                        "CANCELLED_TIMEOUT",
                                        T0,
                                        T0.plusSeconds(60),
                                        BigDecimal.ZERO,
                                        BigDecimal.ZERO,
                                        true),
                                tariff))
                .isInstanceOf(SessionNotBillableException.class);

        assertThatThrownBy(() ->
                        calculator.calculate(
                                new SessionBillingInput(
                                        UUID.randomUUID(),
                                        tariff.getId(),
                                        "FORCE_CLOSED_ADMIN",
                                        T0,
                                        T0.plusSeconds(60),
                                        BigDecimal.ZERO,
                                        BigDecimal.TEN,
                                        true),
                                tariff))
                .isInstanceOf(SessionNotBillableException.class);
    }

    @Test
    void tariffDomainAndEffectiveDatePolicyShouldValidateInvariants() {
        // Negative rate rejected
        assertThatThrownBy(() ->
                        new Tariff(
                                UUID.randomUUID(),
                                "Bad",
                                -1L,
                                10L,
                                10L,
                                1000L,
                                1400L,
                                true,
                                T0,
                                null,
                                UUID.randomUUID(),
                                T0))
                .isInstanceOf(InvalidTariffValuesException.class);

        // effectiveTo <= effectiveFrom rejected
        assertThatThrownBy(() ->
                        new Tariff(
                                UUID.randomUUID(),
                                "Bad Range",
                                100L,
                                10L,
                                10L,
                                1000L,
                                1400L,
                                true,
                                T0,
                                T0,
                                UUID.randomUUID(),
                                T0))
                .isInstanceOf(InvalidTariffValuesException.class);

        // Midnight Asia/Jakarta -> UTC (-7 hours)
        EffectiveDatePolicy policy = new EffectiveDatePolicy(ZoneId.of("Asia/Jakarta"));
        Instant nowUtc = Instant.parse("2026-11-29T10:00:00Z"); // 2026-11-29 17:00 WIB
        Instant resolved = policy.resolveEffectiveFrom(LocalDate.of(2026, 11, 30), nowUtc);
        assertThat(resolved).isEqualTo(Instant.parse("2026-11-29T17:00:00Z"));
        assertThat(policy.isImmediateEffective(resolved, nowUtc)).isFalse();
    }
}
