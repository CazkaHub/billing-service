package com.cazka.billing.tariff.api;

import com.cazka.billing.common.web.ApiResponse;
import com.cazka.billing.common.web.PageMeta;
import com.cazka.billing.config.JwtPrincipal;
import com.cazka.billing.tariff.api.dto.ActiveTariffResponse;
import com.cazka.billing.tariff.api.dto.CreateTariffRequest;
import com.cazka.billing.tariff.api.dto.CreateTariffResponse;
import com.cazka.billing.tariff.api.dto.TariffHistoryItemResponse;
import com.cazka.billing.tariff.application.CreateTariffUseCase;
import com.cazka.billing.tariff.application.GetActiveTariffUseCase;
import com.cazka.billing.tariff.application.GetTariffHistoryUseCase;
import com.cazka.billing.tariff.domain.model.Tariff;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tariffs")
public class TariffController {

    private final GetActiveTariffUseCase getActiveTariffUseCase;
    private final GetTariffHistoryUseCase getTariffHistoryUseCase;
    private final CreateTariffUseCase createTariffUseCase;
    private final Clock clock;

    public TariffController(
            GetActiveTariffUseCase getActiveTariffUseCase,
            GetTariffHistoryUseCase getTariffHistoryUseCase,
            CreateTariffUseCase createTariffUseCase,
            Clock clock) {
        this.getActiveTariffUseCase = getActiveTariffUseCase;
        this.getTariffHistoryUseCase = getTariffHistoryUseCase;
        this.createTariffUseCase = createTariffUseCase;
        this.clock = clock;
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<ActiveTariffResponse>> getActiveTariff() {
        Tariff tariff = getActiveTariffUseCase.execute();
        ActiveTariffResponse data =
                new ActiveTariffResponse(
                        tariff.getId(),
                        tariff.getName(),
                        tariff.getBaseFeeRp(),
                        tariff.getEnergyRateRpPerWh(),
                        tariff.getRentalRateRpPerMinute(),
                        tariff.getMinBalanceRequiredRp(),
                        tariff.getPlnCostRpPerKwh(),
                        tariff.getEffectiveFrom());
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "SUCCESS", "Konfigurasi tarif aktif ditemukan", data, clock.instant()));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<TariffHistoryItemResponse>>> getTariffHistory(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "limit", required = false) Integer limit) {
        Page<Tariff> result = getTariffHistoryUseCase.execute(page, limit);
        List<TariffHistoryItemResponse> items =
                result.getContent().stream()
                        .map(t ->
                                new TariffHistoryItemResponse(
                                        t.getId(),
                                        t.getName(),
                                        t.getBaseFeeRp(),
                                        t.getEnergyRateRpPerWh(),
                                        t.getRentalRateRpPerMinute(),
                                        t.getMinBalanceRequiredRp(),
                                        t.getPlnCostRpPerKwh(),
                                        t.isActive(),
                                        t.getEffectiveFrom(),
                                        t.getEffectiveTo(),
                                        t.getCreatedBy()))
                        .toList();
        PageMeta meta =
                new PageMeta(
                        result.getNumber() + 1,
                        result.getSize(),
                        result.getTotalElements(),
                        result.getTotalPages());
        return ResponseEntity.ok(
                ApiResponse.okPaged(
                        "SUCCESS", "Riwayat tarif berhasil diambil", items, meta, clock.instant()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CreateTariffResponse>> createTariff(
            @Valid @RequestBody CreateTariffRequest request, Authentication authentication) {
        JwtPrincipal principal = extractPrincipal(authentication);
        Tariff created =
                createTariffUseCase.execute(
                        request.getName(),
                        request.getBaseFeeRp(),
                        request.getEnergyRateRpPerWh(),
                        request.getRentalRateRpPerMinute(),
                        request.getMinBalanceRequiredRp(),
                        request.getPlnCostRpPerKwh(),
                        request.getEffectiveDate(),
                        principal.getUserId());
        CreateTariffResponse data =
                new CreateTariffResponse(
                        created.getId(),
                        created.getName(),
                        created.isActive(),
                        created.getEffectiveFrom());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.ok(
                                "TARIFF_CREATED",
                                "Tarif baru berhasil disimpan",
                                data,
                                clock.instant()));
    }

    private JwtPrincipal extractPrincipal(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) {
            throw new AccessDeniedException("Principal tidak valid");
        }
        return principal;
    }
}
