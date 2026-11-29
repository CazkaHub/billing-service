package com.cazka.billing.tariff.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class CreateTariffRequest {

    @NotBlank(message = "Nama tarif wajib diisi")
    @Size(max = 100, message = "Nama tarif maksimal 100 karakter")
    private String name;

    @NotNull(message = "baseFeeRp wajib diisi")
    @Min(value = 0, message = "baseFeeRp tidak boleh negatif")
    private Long baseFeeRp;

    @NotNull(message = "energyRateRpPerWh wajib diisi")
    @Min(value = 0, message = "energyRateRpPerWh tidak boleh negatif")
    private Long energyRateRpPerWh;

    @NotNull(message = "rentalRateRpPerMinute wajib diisi")
    @Min(value = 0, message = "rentalRateRpPerMinute tidak boleh negatif")
    private Long rentalRateRpPerMinute;

    @NotNull(message = "minBalanceRequiredRp wajib diisi")
    @Min(value = 0, message = "minBalanceRequiredRp tidak boleh negatif")
    private Long minBalanceRequiredRp;

    @NotNull(message = "plnCostRpPerKwh wajib diisi")
    @Min(value = 0, message = "plnCostRpPerKwh tidak boleh negatif")
    private Long plnCostRpPerKwh;

    private LocalDate effectiveDate;

    public CreateTariffRequest() {}

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getBaseFeeRp() {
        return baseFeeRp;
    }

    public void setBaseFeeRp(Long baseFeeRp) {
        this.baseFeeRp = baseFeeRp;
    }

    public Long getEnergyRateRpPerWh() {
        return energyRateRpPerWh;
    }

    public void setEnergyRateRpPerWh(Long energyRateRpPerWh) {
        this.energyRateRpPerWh = energyRateRpPerWh;
    }

    public Long getRentalRateRpPerMinute() {
        return rentalRateRpPerMinute;
    }

    public void setRentalRateRpPerMinute(Long rentalRateRpPerMinute) {
        this.rentalRateRpPerMinute = rentalRateRpPerMinute;
    }

    public Long getMinBalanceRequiredRp() {
        return minBalanceRequiredRp;
    }

    public void setMinBalanceRequiredRp(Long minBalanceRequiredRp) {
        this.minBalanceRequiredRp = minBalanceRequiredRp;
    }

    public Long getPlnCostRpPerKwh() {
        return plnCostRpPerKwh;
    }

    public void setPlnCostRpPerKwh(Long plnCostRpPerKwh) {
        this.plnCostRpPerKwh = plnCostRpPerKwh;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public void setEffectiveDate(LocalDate effectiveDate) {
        this.effectiveDate = effectiveDate;
    }
}
