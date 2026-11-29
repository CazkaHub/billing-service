# CAZKA Billing Service (`billing-service`)

Layanan pengelolaan tarif global CAZKA (`tariff_configs`), histori versi tarif dengan *effective date* `00:00 Asia/Jakarta`, serta perhitungan biaya sesi (base fee, rental cost, energy cost, dan estimasi biaya PLN) dalam **integer Rupiah**.

## 1. Endpoints

| API ID | Method | Path | Akses | Deskripsi |
|---|---|---|---|---|
| `API-BIL-01` | `GET` | `/api/v1/tariffs/active` | `OWNER`, `OPERATOR` | Mengambil konfigurasi tarif aktif saat ini. |
| `API-BIL-02` | `GET` | `/api/v1/tariffs/history` | `OWNER`, `OPERATOR` | Mengambil riwayat tarif dengan pagination (`page`, `limit`). |
| `API-BIL-03` | `POST` | `/api/v1/tariffs` | `OWNER` | Membuat versi tarif global baru (default efektif hari ini atau `effectiveDate` `YYYY-MM-DD` `00:00 Asia/Jakarta`). |
| `INT-BIL-01` | `GET` | `/internal/v1/tariffs/active` | Internal | Mengambil snapshot tarif aktif untuk alur Tap In (`core-service`). |
| `INT-BIL-02` | `POST` | `/internal/v1/billing/calculate` | Internal | Menghitung rincian biaya sesi saat Tap Out berdasarkan `tariffId` snapshot sesi. |

## 2. Konfigurasi & Spring Cloud Config

Konfigurasi dikelola melalui `infrastructure` (Spring Cloud Config Server):
- Shared profiles: `postgres`, `jwt`, `observability`
- Service-specific config: `infrastructure/config/billing-service.yml`
- Port default: `8084` (`CAZKA_SERVER_PORT`)

## 3. Manual Database Migration

Billing Service menggunakan PostgreSQL 18 database tunggal `cazka` dengan `spring.jpa.hibernate.ddl-auto: validate` (tanpa Flyway/Liquibase):
- Schema: `src/main/resources/db/manual/001__create_tariff_configs.sql`
- Log eksekusi: `src/main/resources/db/manual/MANUAL_MIGRATION_LOG.md`

## 4. Build, Format & Test

```bash
./mvnw spotless:apply
./mvnw clean verify
```
