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
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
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
        Instant now = clock.instant();
        UUID activeTariffId =
                getActiveTariffUseCase.findActiveOptional().map(Tariff::getId).orElse(null);
        Page<Tariff> result = getTariffHistoryUseCase.execute(page, limit);
        UUID latestIncomingId =
                result.getContent().stream()
                        .filter(t -> t.getEffectiveFrom().isAfter(now))
                        .max(Comparator.comparing(Tariff::getCreatedAt))
                        .map(Tariff::getId)
                        .orElse(null);

        List<TariffHistoryItemResponse> items =
                result.getContent().stream()
                        .map(
                                t -> {
                                    String status =
                                            resolveStatus(t, activeTariffId, latestIncomingId);
                                    boolean currentlyActive = "ACTIVE".equals(status);
                                    return new TariffHistoryItemResponse(
                                            t.getId(),
                                            t.getName(),
                                            t.getBaseFeeRp(),
                                            t.getEnergyRateRpPerWh(),
                                            t.getRentalRateRpPerMinute(),
                                            t.getMinBalanceRequiredRp(),
                                            t.getPlnCostRpPerKwh(),
                                            currentlyActive,
                                            status,
                                            t.getEffectiveFrom(),
                                            t.getEffectiveTo(),
                                            t.getCreatedBy());
                                })
                        .sorted(
                                Comparator.comparingInt(
                                        item -> statusSortRank(item.getStatus())))
                        .toList();
        PageMeta meta =
                new PageMeta(
                        result.getNumber() + 1,
                        result.getSize(),
                        result.getTotalElements(),
                        result.getTotalPages());
        return ResponseEntity.ok(
                ApiResponse.okPaged(
                        "SUCCESS", "Riwayat tarif berhasil diambil", items, meta, now));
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
        Instant now = clock.instant();
        String status =
                created.getEffectiveFrom().isAfter(now)
                        ? "INCOMING"
                        : (created.isActive() ? "ACTIVE" : "EXPIRED");
        CreateTariffResponse data =
                new CreateTariffResponse(
                        created.getId(),
                        created.getName(),
                        "ACTIVE".equals(status),
                        status,
                        created.getEffectiveFrom());
        String message =
                "INCOMING".equals(status)
                        ? "Tarif baru dijadwalkan berlaku pada 00:00 WIB"
                        : "Tarif baru berhasil disimpan";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("TARIFF_CREATED", message, data, now));
    }

    private String resolveStatus(Tariff tariff, UUID activeTariffId, UUID latestIncomingId) {
        if (activeTariffId != null && activeTariffId.equals(tariff.getId())) {
            return "ACTIVE";
        }
        if (latestIncomingId != null && latestIncomingId.equals(tariff.getId())) {
            return "INCOMING";
        }
        return "EXPIRED";
    }

    private int statusSortRank(String status) {
        if ("ACTIVE".equals(status)) {
            return 0;
        }
        if ("INCOMING".equals(status)) {
            return 1;
        }
        return 2;
    }

    private JwtPrincipal extractPrincipal(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) {
            throw new AccessDeniedException("Principal tidak valid");
        }
        return principal;
    }
}
