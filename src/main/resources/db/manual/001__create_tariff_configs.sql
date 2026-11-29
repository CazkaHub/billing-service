-- ============================================================================
-- Migration: 001__create_tariff_configs.sql
-- Service:   billing-service
-- Database:  cazka (PostgreSQL 18)
-- Purpose:   Create Billing-owned table tariff_configs per CAZKA ERD v0.4
--            with integer Rupiah columns, non-negative checks, effective range
--            check, and partial unique index enforcing at most one active row.
--
-- Pre-checks (run manually before applying):
--   SELECT current_database(); -- expected: cazka
--   SELECT to_regclass('public.tariff_configs');
-- ============================================================================

BEGIN;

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

CREATE UNIQUE INDEX IF NOT EXISTS uq_tariff_configs_one_active
    ON tariff_configs ((1))
    WHERE is_active = TRUE;

CREATE INDEX IF NOT EXISTS idx_tariff_configs_effective_from
    ON tariff_configs (effective_from DESC, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tariff_configs_active_effective
    ON tariff_configs (is_active, effective_from DESC);

COMMIT;

-- ============================================================================
-- Post-check validation queries:
--   SELECT table_name FROM information_schema.tables
--    WHERE table_schema = 'public' AND table_name = 'tariff_configs';
--   \d tariff_configs
--
-- Rollback / Recovery Note (only if no sessions reference tariff_configs):
--   BEGIN;
--   DROP TABLE IF EXISTS tariff_configs;
--   COMMIT;
-- ============================================================================
