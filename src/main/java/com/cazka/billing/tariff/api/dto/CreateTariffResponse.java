package com.cazka.billing.tariff.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public class CreateTariffResponse {

    private final UUID id;
    private final String name;
    private final boolean isActive;
    private final Instant effectiveFrom;

    public CreateTariffResponse(UUID id, String name, boolean isActive, Instant effectiveFrom) {
        this.id = id;
        this.name = name;
        this.isActive = isActive;
        this.effectiveFrom = effectiveFrom;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @JsonProperty("isActive")
    public boolean isActive() {
        return isActive;
    }

    public Instant getEffectiveFrom() {
        return effectiveFrom;
    }
}
