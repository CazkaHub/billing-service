CREATE TABLE IF NOT EXISTS tariff_configs (
    id                        UUID                     PRIMARY KEY,
    name                      VARCHAR(100)             NOT NULL,
    base_fee_rp               BIGINT                   NOT NULL DEFAULT 0,
    energy_rate_rp_per_wh     BIGINT                   NOT NULL,
    rental_rate_rp_per_minute BIGINT                   NOT NULL,
    min_balance_required_rp   BIGINT                   NOT NULL,
    pln_cost_rp_per_kwh       BIGINT                   NOT NULL,
    is_active                 BOOLEAN                  NOT NULL DEFAULT TRUE,
    effective_from            TIMESTAMP WITH TIME ZONE NOT NULL,
    effective_to              TIMESTAMP WITH TIME ZONE,
    created_by                UUID                     NOT NULL,
    created_at                TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_tariff_configs_nonnegative_values CHECK (
        base_fee_rp >= 0
        AND energy_rate_rp_per_wh >= 0
        AND rental_rate_rp_per_minute >= 0
        AND min_balance_required_rp >= 0
        AND pln_cost_rp_per_kwh >= 0
    ),
    CONSTRAINT ck_tariff_configs_effective_range CHECK (
        effective_to IS NULL OR effective_to > effective_from
    )
);
