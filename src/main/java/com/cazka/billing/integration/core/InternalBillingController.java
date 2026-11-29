package com.cazka.billing.integration.core;

import com.cazka.billing.integration.core.dto.CalculateSessionBillRequest;
import com.cazka.billing.integration.core.dto.CalculateSessionBillResponse;
import com.cazka.billing.integration.core.dto.InternalActiveTariffResponse;
import com.cazka.billing.pricing.application.CalculateSessionBillUseCase;
import com.cazka.billing.pricing.domain.model.BillingBreakdown;
import com.cazka.billing.pricing.domain.model.SessionBillingInput;
import com.cazka.billing.tariff.application.GetActiveTariffUseCase;
import com.cazka.billing.tariff.domain.model.Tariff;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1")
public class InternalBillingController {

    private final GetActiveTariffUseCase getActiveTariffUseCase;
    private final CalculateSessionBillUseCase calculateSessionBillUseCase;

    public InternalBillingController(
            GetActiveTariffUseCase getActiveTariffUseCase,
            CalculateSessionBillUseCase calculateSessionBillUseCase) {
        this.getActiveTariffUseCase = getActiveTariffUseCase;
        this.calculateSessionBillUseCase = calculateSessionBillUseCase;
    }

    @GetMapping("/tariffs/active")
    public ResponseEntity<InternalActiveTariffResponse> getActiveTariffInternal() {
        Tariff tariff = getActiveTariffUseCase.execute();
        return ResponseEntity.ok(
                new InternalActiveTariffResponse(
                        tariff.getId(),
                        tariff.getName(),
                        tariff.getBaseFeeRp(),
                        tariff.getEnergyRateRpPerWh(),
                        tariff.getRentalRateRpPerMinute(),
                        tariff.getMinBalanceRequiredRp(),
                        tariff.getPlnCostRpPerKwh(),
                        tariff.getEffectiveFrom()));
    }

    @PostMapping("/billing/calculate")
    public ResponseEntity<CalculateSessionBillResponse> calculateSessionBill(
            @Valid @RequestBody CalculateSessionBillRequest request) {
        SessionBillingInput input =
                new SessionBillingInput(
                        request.getSessionId(),
                        request.getTariffId(),
                        request.getSessionStatus(),
                        request.getRentalStartedAt(),
                        request.getEndTime(),
                        request.getInitialMeterWh(),
                        request.getFinalMeterWh(),
                        request.isMeterValid());
        BillingBreakdown breakdown = calculateSessionBillUseCase.execute(input);
        return ResponseEntity.ok(
                new CalculateSessionBillResponse(
                        breakdown.getSessionId(),
                        breakdown.getTariffId(),
                        breakdown.getRentalDurationSeconds(),
                        breakdown.getRentalMinutes(),
                        breakdown.getTotalEnergyWh(),
                        breakdown.getBaseCostRp(),
                        breakdown.getRentalCostRp(),
                        breakdown.getEnergyCostRp(),
                        breakdown.getTotalCostRp(),
                        breakdown.getEstimatedPlnCostRp()));
    }
}
