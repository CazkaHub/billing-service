---
document_id: CAZKA-IMPL-BIL-001
title: CAZKA Billing Service Actual Implementation Specification
version: "1.0"
status: implemented_and_verified
language: id-ID
last_updated: 2026-11-29
parent_document:
  document_id: CAZKA-PRD-GEN-ENG-001
  version: "1.1"
source_prd:
  document_id: CAZKA-PRD-BIL-001
  version: "0.1"
reconciliation_log:
  document_id: CAZKA-REC-LOG-001
  path: ../CAZKA_Implementation_Decisions_and_Reconciliation_Log.md
service: Billing Service
repository: billing-service
port: 8084
runtime_environment: development
audience:
  - CAZKA project team
  - Backend developers
  - Frontend developers
  - Core Service developers
  - AI assistants and coding agents
---

# CAZKA — Billing Service Actual Implementation Specification (v1.0)

> **Dokumen implementasi aktual (as-built).** Dokumen ini mengikuti struktur `CAZKA_Billing_Service_PRD_v0.1.md`, mencerminkan implementasi kode, konfigurasi Config Server, manual SQL migration, kontrak public & internal API, formula billing, dan verifikasi test yang benar-benar telah dibangun pada `billing-service` dan `infrastructure`.

---

## 1. Kontrol Dokumen

| Atribut | Nilai |
|---|---|
| Nama dokumen | Billing Service Actual Implementation Specification |
| Document ID | `CAZKA-IMPL-BIL-001` |
| Versi | `1.0` |
| Status dokumen | Implemented & Verified (`mvnw spotless:apply clean verify` BUILD SUCCESS) |
| Parent PRD | `CAZKA-PRD-GEN-ENG-001` v1.1 |
| Source Service PRD | `CAZKA-PRD-BIL-001` v0.1 |
| Reconciliation Log | `CAZKA_Implementation_Decisions_and_Reconciliation_Log.md` (`REC-BIL-01` .. `REC-BIL-06`) |
| Repository | `billing-service` (+ `infrastructure/config/billing-service.yml`) |
| Port default | `8084` (`CAZKA_SERVER_PORT`) |
| Runtime environment | `development` |

---

## 2. Ringkasan Service Aktual

`billing-service` mengelola tarif global CAZKA (`tariff_configs`), riwayat versi tarif dengan *effective date* `00:00 Asia/Jakarta` (disimpan UTC), penyediaan snapshot tarif aktif untuk Tap In (`INT-BIL-01`), dan perhitungan biaya sesi deterministik (`INT-BIL-02`) menggunakan integer Rupiah (`BIGINT` / `long`) tanpa floating-point.

### 2.1 Kapabilitas yang Terimplementasi
1. `API-BIL-01` (`GET /api/v1/tariffs/active`, `OWNER`/`OPERATOR`): Resolusi tarif efektif saat ini berdasarkan `effective_from <= now AND (effective_to IS NULL OR effective_to > now)`.
2. `API-BIL-02` (`GET /api/v1/tariffs/history?page=&limit=`, `OWNER`/`OPERATOR`): Riwayat tarif terurut `effective_from DESC, created_at DESC`.
3. `API-BIL-03` (`POST /api/v1/tariffs`, `OWNER` saja; `OPERATOR` -> `403 ERR_FORBIDDEN_ROLE`): Pembuatan tarif baru dengan validasi nilai non-negatif, konversi `effectiveDate` (`YYYY-MM-DD` `00:00 Asia/Jakarta` -> UTC), serta penutupan atomik (`PESSIMISTIC_WRITE`) tarif aktif sebelumnya bila berlaku hari ini.
4. `INT-BIL-01` (`GET /internal/v1/tariffs/active`): Snapshot tarif aktif untuk `core-service` saat Tap In.
5. `INT-BIL-02` (`POST /internal/v1/billing/calculate`): Perhitungan biaya sesi berdasarkan `tariffId` snapshot (bukan tarif aktif terbaru), menolak meter invalid/null/reset/`final < initial` (`422 ERR_INVALID_ENERGY_READING`), menolak `CANCELLED_TIMEOUT`/`FORCE_CLOSED_ADMIN` (`422 ERR_SESSION_NOT_BILLABLE`), dan menolak `tariffId` tidak ditemukan (`404 ERR_TARIFF_NOT_FOUND`).

---

## 3. Arsitektur dan Stack Teknologi Aktual

- **Stack**: Java 25, Spring Boot `4.1.1`, Spring Cloud `2025.1.5` (`spring-cloud-starter-config`), PostgreSQL 18 (`cazka`), Spring Data JPA + Hibernate (`ddl-auto: validate`, `open-in-view: false`), Nimbus JOSE + JWT `10.0.2` (RS256 public key verifier), Logback JSON (`logstash-logback-encoder:8.1`), Micrometer + OTel OTLP, Spotless `3.11.0` (AOSP).
- **Arsitektur**: Lightweight Hexagonal Architecture (*package-by-feature*: `tariff`, `pricing`, `integration/core`, `config`, `common`). Layer `domain` 100% bebas Spring/JPA/HTTP. Seluruh DTO berupa Java class biasa (0 `record`).

---

## 4. Kontrak API Aktual

### 4.1 Public API (`/api/v1/tariffs`)
- **`GET /api/v1/tariffs/active`** (`API-BIL-01`, `OWNER`/`OPERATOR`):
  - `200 OK` (`SUCCESS`): `{ id, name, baseFeeRp, energyRateRpPerWh, rentalRateRpPerMinute, minBalanceRequiredRp, plnCostRpPerKwh, effectiveFrom }`
  - `404` `ERR_ACTIVE_TARIFF_NOT_FOUND`
- **`GET /api/v1/tariffs/history?page=1&limit=20`** (`API-BIL-02`, `OWNER`/`OPERATOR`):
  - `200 OK` (`SUCCESS`): array item `{ id, name, baseFeeRp, energyRateRpPerWh, rentalRateRpPerMinute, minBalanceRequiredRp, plnCostRpPerKwh, isActive, effectiveFrom, effectiveTo, createdBy }`
  - `400` `ERR_INVALID_TARIFF_VALUES` (page < 1 atau limit di luar 1..100)
- **`POST /api/v1/tariffs`** (`API-BIL-03`, `OWNER` saja):
  - Request: `{ name, baseFeeRp, energyRateRpPerWh, rentalRateRpPerMinute, minBalanceRequiredRp, plnCostRpPerKwh, effectiveDate? }`
  - `201 Created` (`TARIFF_CREATED`): `{ id, name, isActive, effectiveFrom }`
  - `400` `ERR_INVALID_TARIFF_VALUES`, `403` `ERR_FORBIDDEN_ROLE`

### 4.2 Internal API (`/internal/v1`)
- **`GET /internal/v1/tariffs/active`** (`INT-BIL-01`):
  - `200 OK`: `{ id, name, baseFeeRp, energyRateRpPerWh, rentalRateRpPerMinute, minBalanceRequiredRp, plnCostRpPerKwh, effectiveFrom }`
- **`POST /internal/v1/billing/calculate`** (`INT-BIL-02` — *reconciliation `REC-BIL-04`*):
  - Request: `{ sessionId, tariffId, sessionStatus, rentalStartedAt, endTime, initialMeterWh, finalMeterWh, meterValid }`
  - `200 OK`: `{ sessionId, tariffId, rentalDurationSeconds, rentalMinutes, totalEnergyWh, baseCostRp, rentalCostRp, energyCostRp, totalCostRp, estimatedPlnCostRp }`
  - Errors: `404 ERR_TARIFF_NOT_FOUND`, `422 ERR_INVALID_ENERGY_READING`, `422 ERR_SESSION_NOT_BILLABLE`, `400 ERR_INVALID_TARIFF_VALUES`.

---

## 5. Formula Billing Aktual (`SessionBillCalculator`)

- `rentalDurationSeconds = Duration.between(rentalStartedAt, endTime).getSeconds()` (ditolak jika `< 0`).
- `rentalMinutes = (durationSeconds == 0) ? 0 : (durationSeconds + 59) / 60` (`CEILING(durationSeconds / 60)`).
- `rentalCostRp = rentalMinutes * rentalRateRpPerMinute` (`BigDecimal.longValueExact()`).
- `totalEnergyWh = finalMeterWh.subtract(initialMeterWh)` (tidak dibulatkan sebelum perkalian; ditolak jika `meterValid == false`, salah satu null, negatif, atau `final < initial`).
- `energyCostRp = CEILING(totalEnergyWh * energyRateRpPerWh)` (`BigDecimal.setScale(0, RoundingMode.CEILING).longValueExact()`).
- `totalCostRp = Math.addExact(Math.addExact(baseCostRp, rentalCostRp), energyCostRp)`.
- `estimatedPlnCostRp = CEILING((totalEnergyWh * plnCostRpPerKwh) / 1000)` (`REC-BIL-05`).

---

## 6. Data Model, Config Server & Observability

- **Manual SQL Migration**: [001__create_tariff_configs.sql](src/main/resources/db/manual/001__create_tariff_configs.sql) — satu tabel `tariff_configs` dengan check constraint non-negatif, check `effective_to > effective_from`, dan partial unique index `uq_tariff_configs_one_active` (`WHERE is_active = TRUE`).
- **Config Server**: `application.yml` me-load `postgres,jwt,observability` + `Infrastructure/config/billing-service.yml` (`CAZKA_SERVER_PORT:8084`, `CAZKA_BILLING_TIMEZONE:Asia/Jakarta`, `DEFAULT_PAGE_SIZE:20`, `MAX_PAGE_SIZE:100`).
- **Logging**: Logback JSON (`logback-spring.xml`) dengan MDC allowlist (`requestId`, `traceId`, `spanId`, `operation`, `durationMs`, `outcome`, `errorCode`, `userId`, `tariffId`, `sessionId`).

---

## 7. Hasil Verifikasi & Testing Aktual

Perintah: `./mvnw spotless:apply clean verify` (`-Dmaven.compiler.release=23` pada mesin lokal JDK 23).

| Test Suite | Cakupan | Hasil |
|---|---|---|
| `SessionBillCalculatorTest` (5 test) | Boundary rental (0s/1s/60s/61s), fractional Wh CEILING, PLN estimate, invalid/null/underflow meter, `CANCELLED_TIMEOUT`/`FORCE_CLOSED_ADMIN`, negative rate, effective range, midnight `Asia/Jakarta` | **PASS (5/5)** |
| `BillingIntegrationTest` (2 test) | Full lifecycle `API-BIL-01..03`, `OWNER` vs `OPERATOR` RBAC (`403 ERR_FORBIDDEN_ROLE`), `404 ERR_ACTIVE_TARIFF_NOT_FOUND`, `400 ERR_INVALID_TARIFF_VALUES`, snapshot immutability, `INT-BIL-01`, `INT-BIL-02`, `X-Request-Id` | **PASS (2/2)** |
| `BillingServiceApplicationTests` (1 test) | Context load | **PASS (1/1)** |
| `BillingPostgresTestcontainersTest` (1 test) | `001__create_tariff_configs.sql` + `ddl-auto: validate` pada `postgres:18-alpine` | **SKIPPED** (Docker daemon tidak aktif di sesi lokal) |
| Spotless | Google Java Format AOSP | **PASS (clean)** |
