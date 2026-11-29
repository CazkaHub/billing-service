---
document_id: CAZKA-PRD-BIL-001
title: CAZKA Billing Service Product Requirements Document
version: "0.1"
status: draft_for_review
language: id-ID
last_updated: 2026-11-22
parent_document:
  document_id: CAZKA-PRD-GEN-001
  version: "1.1"
  title: CAZKA General & Engineering PRD
related_artifacts:
  - CAZKA_ERD_v0.4.dbml
  - CAZKA_Individual_Repository_PRD_Template_v0.8.md
repository: billing-service
service: Billing Service
port: 8084
audience:
  - CAZKA project team
  - Backend developers
  - Frontend developers
  - Core Service developers
  - AI assistants and coding agents
---

# CAZKA — Billing Service PRD

> Dokumen ini menetapkan requirement, batas tanggung jawab, kontrak, model data, serta panduan implementasi untuk repository `billing-service`. Dokumen ini merupakan turunan dari General & Engineering PRD v1.1 dan harus dibaca bersama ERD v0.4 serta API Schema.

## Instruksi untuk AI dan Kontributor

1. General & Engineering PRD v1.1 adalah baseline induk. Business rules yang telah disetujui tidak boleh diubah melalui PRD ini.
2. Pertahankan API ID, HTTP method, path, role, dan response envelope dari API Schema. Field tarif lama yang bertentangan dengan ERD v0.4 harus dicatat sebagai reconciliation, bukan dipakai kembali.
3. Billing Service memiliki tabel `tariff_configs` saja. Satu PostgreSQL database `cazka` digunakan seluruh service; logical ownership tidak berarti service lain boleh mengakses tabel Billing secara langsung.
4. Billing Service bukan pemilik kartu, saldo, wallet ledger, charging session, telemetry, atau analytics. Jangan menambah tabel milik domain tersebut ke repository ini.
5. Seluruh nominal uang adalah integer Rupiah. Jangan menggunakan `float` atau `double` untuk nilai uang atau perhitungan finansial.
6. Semua Java request/response DTO wajib berupa Java class biasa, bukan `record`. Jangan mengembalikan JPA Entity langsung sebagai response.
7. Konfigurasi menggunakan YAML dan Spring Cloud Config Client. Service tidak mengambil secret langsung dari AWS Secrets Manager dan tidak menerima secret injection terpisah.
8. Gunakan Logback + SLF4J dengan structured JSON dan MDC. Jangan mencatat secret, credential, atau seluruh request/response DTO.
9. Database migration dilakukan dengan manual SQL yang direview dan dieksekusi manual. Flyway, Liquibase, dan Hibernate auto-migration tidak digunakan.
10. Jangan menambahkan endpoint atau mengubah payload tanpa pembaruan API Schema dan approval. Semua kontrak kalkulasi internal yang belum tersedia harus tetap berstatus `PENDING`.
11. Jangan menghidupkan kembali TOPUP, REFUND otomatis, overtime fee, max daily fee, atau tariff time-block/kWh sebagai model tarif aktif.
12. Dokumen ini tidak mendefinisikan CI/CD maupun deployment.

## Status Keputusan

| Status | Makna |
|---|---|
| `DISETUJUI` | Ditentukan oleh General & Engineering PRD atau keputusan eksplisit pemilik proyek. |
| `PROPOSAL DISETUJUI` | Rekomendasi teknis yang telah disetujui sebagai standar engineering. |
| `PENDING` | Belum ada keputusan/kontrak final; implementasi yang bergantung padanya tidak boleh mengarang perilaku. |
| `NOT APPLICABLE` | Tidak relevan untuk Billing Service; alasannya harus dicantumkan. |
| `OUT OF SCOPE` | Bukan tanggung jawab Billing Service atau bukan fitur prototype. |

---

# 1. Kontrol Dokumen dan Riwayat Versi

| Atribut | Nilai |
|---|---|
| Nama dokumen | Billing Service PRD |
| Document ID | `CAZKA-PRD-BIL-001` |
| Repository | `billing-service` |
| Service | Billing Service |
| Versi | `0.1` |
| Status | Draft untuk review |
| Parent document | General & Engineering PRD v1.1 |
| ERD baseline | CAZKA ERD v0.4 |
| Template baseline | Individual Repository PRD Template v0.8 |
| Port runtime lokal | `8084` |
| Runtime environment | `development` (satu-satunya runtime environment prototype) |
| Pemilik | Tim proyek CAZKA |
| Format | Markdown |

### 1.1 Riwayat Versi

| Versi | Tanggal | Perubahan | Status |
|---|---|---|---|
| 0.1 | 22 Nov 2026 | PRD individual pertama Billing Service berdasarkan General & Engineering PRD v1.1, API Schema, ERD v0.4, dan Enum Catalog. | Draft untuk review |

---

# 2. Referensi dan Source Artifacts

| Artefak | Versi/ID | Bagian yang digunakan | Catatan konsistensi |
|---|---|---|---|
| General & Engineering PRD | v1.1 | Repository scope, architecture, billing rules, API convention, database, security, logging, testing, configuration. | Parent baseline. |
| API Schema | `Teks yang ditempel (1).txt` | `API-BIL-01` sampai `API-BIL-03`. | Route dan akses dipertahankan; field request/response contoh masih memakai model tarif lama dan wajib direkonsiliasi. |
| ERD | `CAZKA_ERD_v0.4.dbml` | `tariff_configs`. | Sumber struktur tabel Billing Service. |
| ERD Review Notes | `CAZKA_ERD_v0.4_Review_Notes.md` | Perubahan Billing Service dan manual SQL migration. | Tarif global, field tarif baru, nilai uang integer, record tarif yang digunakan sesi tidak boleh mengubah nilai tarifnya. |
| Enum Catalog | `Markdown yang ditempel (1)(1).md` | Pemeriksaan enum yang digunakan Billing. | Tidak ada kelompok enum khusus Billing pada katalog yang tersedia; `is_active` adalah boolean dan bukan enum. |
| MQTT Catalog | General & Engineering PRD v1.1 Section 12.4 | Katalog MQTT. | Tidak ada MQTT topic yang dimiliki/dipublikasikan Billing Service. |
| Individual Repository PRD Template | v0.8 | Struktur dan kedalaman PRD individual. | Diikuti dan disesuaikan untuk service ini. |
| Auth Service PRD | v0.8 | Referensi penerapan autentikasi/authorization lintas-service. | Billing tidak memiliki tabel user atau mengelola token. |

## 2.1 Urutan Repository

Repository `billing-service` adalah repository backend berikutnya setelah `auth-service` berdasarkan susunan repository resmi CAZKA. Alokasi port `8084` mengikuti General & Engineering PRD v1.1 Section 6.4.

---

# 3. Component Overview

Billing Service adalah microservice yang mengelola konfigurasi tarif global CAZKA, riwayat versi tarif, penyelesaian effective date, penyediaan tariff snapshot untuk sesi baru, dan perhitungan komponen biaya berdasarkan tarif yang telah dikunci untuk sesi tersebut.

Billing Service memastikan satu sumber aturan tarif digunakan pada seluruh station. Satu sesi menggunakan tariff ID yang diperoleh pada saat Tap In. Perubahan tarif baru tidak boleh mengubah nilai ekonomi yang berlaku untuk sesi yang telah dimulai.

Billing Service digunakan oleh:

- `cazka-dashboard` melalui API Gateway untuk membaca tarif aktif, melihat riwayat, dan membuat tarif baru.
- `core-service`/service orchestration untuk memperoleh konfigurasi tarif pada alur Tap In dan menggunakan hasil perhitungan pada alur Tap Out melalui kontrak internal yang harus difinalisasi.
- `session-service` sebagai pemilik record charging session yang menyimpan tariff ID dan billing breakdown; Billing tidak menulis tabel Session secara langsung.
- `analytics-service` secara tidak langsung melalui data tarif/biaya yang relevan; Analytics tetap menghitung agregasi bisnisnya sendiri.

## 3.1 Tujuan Service

1. Menyediakan satu konfigurasi tarif global yang berlaku untuk seluruh station.
2. Menyediakan pembacaan tarif aktif dan riwayat tarif.
3. Menyediakan pembuatan versi tarif baru oleh OWNER.
4. Menjamin effective date tarif mengikuti pukul 00.00 `Asia/Jakarta`.
5. Menjaga nilai tarif historis yang digunakan sesi agar tidak berubah.
6. Menjadi pemilik aturan perhitungan base fee, energy cost, rental cost, dan total cost.
7. Menolak perhitungan energi jika baseline/final meter tidak valid atau tidak dapat dipercaya.
8. Memberikan data tarif dan hasil perhitungan kepada orchestrator melalui kontrak internal yang sah, bukan melalui akses langsung ke database Billing.

## 3.2 Non-goals

- Mengurangi saldo kartu atau membuat wallet transaction.
- Menyelesaikan Tap In/Tap Out atau mengubah status charging session.
- Mengelola kartu RFID, UID hash, atau saldo.
- Mengelola session state, meter telemetry, door/lock/relay state.
- Mengelola biaya operasional PLN aktual atau pembayaran kepada PLN.
- Menghitung revenue aggregation, trend, peak hour, atau locker utilization.
- Menyediakan top-up, refund otomatis, overtime fee, maximum session duration charge, atau maximum daily fee.

---

# 4. Responsibilities, Scope, dan Boundary

## 4.1 In Scope

- Memiliki dan mengelola tabel `tariff_configs`.
- Mengambil tariff configuration aktif berdasarkan effective interval.
- Membuat tariff record baru sesuai otorisasi OWNER.
- Menyajikan tarif aktif dan histori perubahan tarif.
- Menjaga histori tarif dan lifecycle `effective_from`, `effective_to`, serta `is_active`.
- Memvalidasi nilai tarif non-negatif dan rentang effective date.
- Mengunci nilai tarif yang digunakan oleh charging session.
- Menjalankan perhitungan biaya berdasarkan data sesi yang tervalidasi.
- Menghasilkan billing breakdown dan error yang terdefinisi untuk data tidak valid.
- Menerapkan logging, metrics, tracing, security, dan testing sesuai standar CAZKA.

## 4.2 Out of Scope

| Area | Owner | Batas Billing Service |
|---|---|---|
| Login, JWT issue/refresh/logout, user master | Auth Service | Hanya menerima identitas/role yang telah diverifikasi dari jalur API yang disetujui. |
| HTTP routing dan edge token handling | API Gateway | Tidak menjadi gateway atau entry point publik sendiri. |
| Session start/complete, snapshot storage, tap history | Session Service | Menghasilkan perhitungan; tidak menulis `charging_sessions`. |
| Card validation, saldo, debit, wallet ledger | Card Service | Menghasilkan amount tagihan; tidak mengurangi saldo. |
| Tap orchestration, command/display | Core Service | Tidak menerima MQTT tap atau mengendalikan ESP32. |
| Telemetry ingestion dan PZEM reading | Telemetry Service | Mengonsumsi nilai meter yang sudah tervalidasi dari orchestrator/service pemilik data. |
| Analytics aggregation | Analytics Service | Menyimpan komponen tarif PLN untuk consumer; tidak mengelola dashboard analytics. |
| Spring Cloud Config dan secret retrieval | `infrastructure` | Billing hanya menjadi Config Client. |
| Hardware safety | `cazka-esp32` | Tidak mengirim command relay/lock dan tidak bergantung pada kalkulasi Billing untuk local fail-safe. |

## 4.3 Data Ownership

| Database | Tabel | Logical owner | Fungsi |
|---|---|---|---|
| `cazka` | `tariff_configs` | Billing Service | Tarif aktif, tarif historis, effective interval, nilai rate, pencatat pembuat tarif. |

Ketentuan database:

- CAZKA menggunakan satu database PostgreSQL 18 bernama `cazka` untuk seluruh tabel.
- `TableGroup billing_service` pada ERD hanya penanda logical ownership, bukan database atau schema terpisah.
- Billing Service hanya boleh mengakses `tariff_configs` melalui role database miliknya setelah role/grant final ditetapkan.
- `created_by` adalah logical UUID reference ke `auth-service.users.id`, bukan physical foreign key lintas-service.
- Billing tidak boleh membaca tabel `users`, `charging_sessions`, `cards`, `wallet_transactions`, atau tabel Analytics secara langsung.
- Pemisahan database role dan SQL GRANT per service merupakan rekomendasi least-privilege; nama role dan privilege final berstatus `PENDING` pada General & Engineering PRD.

## 4.4 Repository Interaction

| Consumer/provider | Arah | Kapabilitas | Contract | Catatan |
|---|---|---|---|---|
| `cazka-dashboard` melalui API Gateway | Dashboard → Billing | Get active tariff, tariff history, create tariff. | `API-BIL-01` s.d. `API-BIL-03`. | API public tidak diekspos langsung dari Billing ke internet. |
| Core/orchestration | Core → Billing | Mendapatkan tariff aktif untuk Tap In. | `INT-BIL-01`. | Katalog hanya menyebut fungsi; transport, payload, auth internal, dan schema response perlu ditetapkan. |
| Core/orchestration | Core ↔ Billing | Mengirim data sesi untuk calculation dan menerima billing breakdown saat Tap Out. | Belum ada kontrak internal calculation yang disetujui. | `PENDING`; jangan membuat endpoint ID atau payload final tanpa reconciliation. |
| Session Service | Billing → Session melalui orchestrator | Hasil calculation dapat disimpan oleh Session Service ke `charging_sessions`. | `INT-SES-03` dan kontrak orchestrator terkait. | Billing tidak melakukan direct DB write. |
| Card Service | Core → Card | Charge amount secara atomik. | `INT-CRD-02`. | Card Service yang bertanggung jawab atas debit/idempotency ledger; bukan Billing. |
| Analytics Service | Billing/session data → Analytics | Rate PLN dan biaya/energi sesi digunakan untuk estimasi margin. | Contract Analytics yang berlaku. | Perhitungan aggregasi tetap di Analytics; formula pembulatan biaya PLN belum ditetapkan. |

---

# 5. Actors, Roles, dan Permissions

| Aktor | Hak terhadap Billing | Batasan |
|---|---|---|
| OWNER | Melihat tarif aktif, melihat riwayat, membuat tarif baru. | Satu-satunya role yang dapat membuat atau mengubah konfigurasi tarif melalui API-BIL-03. |
| OPERATOR | Melihat tarif aktif dan riwayat. | Tidak boleh membuat atau mengubah tarif. |
| Core Service identity | Membaca tariff data dan menggunakan billing calculation melalui kontrak internal yang disetujui. | Tidak dapat membuat tarif. Tidak boleh membaca DB Billing langsung. |
| API Gateway | Meneruskan request dashboard sesuai route, token, Request ID. | Tidak menggantikan authorization check Billing. |
| Analytics Service | Menggunakan informasi rate/hasil biaya yang disediakan lewat kontrak resmi. | Tidak boleh membaca `tariff_configs` secara langsung. |

Authorization wajib ditegakkan oleh Billing Service pada public endpoint. UI dashboard yang menyembunyikan tombol hanya merupakan UX, bukan security boundary.

---

# 6. Architecture dan Dependencies

## 6.1 Architecture Style

Billing Service menggunakan Lightweight Hexagonal Architecture dengan package-by-feature dan pemisahan layer. Domain pricing dan tariff tidak boleh bergantung pada Spring MVC, JPA, AWS, atau API Gateway.

```text
HTTP Request (via API Gateway)
          |
          v
Tariff Controller / API DTO
          |
          v
Application Use Case
          |
          +----------------------+
          |                      |
          v                      v
Tariff Domain / Policy     Pricing Domain Service
          |                      |
          v                      v
Tariff Repository Port     Billing Breakdown Result
          |
          v
JPA Repository Adapter
          |
          v
PostgreSQL database: cazka
          |
          +-- tariff_configs (Billing-owned table only)
```

Untuk alur calculation lintas-service, Billing Domain menerima input snapshot dari orchestrator melalui kontrak internal yang akan ditetapkan. Billing tidak mengambil session data dengan query langsung ke tabel `charging_sessions`.

## 6.2 Dependencies

| Dependency | Penggunaan | Status |
|---|---|---|
| Java 25 | Backend language | DISETUJUI |
| Spring Boot 4.1.1 | Application framework | DISETUJUI |
| Maven | Build tool | DISETUJUI |
| Spring Web | REST controller API-BIL | Implementation standard |
| Spring Security | Authentication/authorization integration | Mengikuti konfigurasi CAZKA; details depend on Gateway/service security design. |
| Spring Data JPA + Hibernate | Persistence `tariff_configs` | PROPOSAL DISETUJUI |
| PostgreSQL 18 | Database tunggal `cazka` | DISETUJUI |
| Spring Cloud Config Client | Mengambil YAML dan resolved properties | DISETUJUI |
| Logback + SLF4J | Application logging | DISETUJUI |
| Micrometer + OpenTelemetry | Metrics dan tracing | DISETUJUI |
| CloudWatch Agent / CloudWatch / X-Ray | AWS observability backend | DISETUJUI |
| AWS IoT SDK/MQTT client | Tidak diperlukan | NOT APPLICABLE: Billing tidak berkomunikasi langsung dengan AWS IoT Core. |

---

# 7. Business Flow dan State Transition

## 7.1 Read Active Tariff — API-BIL-01

1. Dashboard meminta tarif aktif melalui API Gateway.
2. API Gateway meneruskan request ke Billing dengan `X-Request-Id` dan identity/role yang tervalidasi.
3. Billing memeriksa authorization: OWNER atau OPERATOR.
4. Billing mencari satu tarif yang efektif pada waktu saat ini menurut effective interval dan aturan aktivasi yang telah disepakati.
5. Jika ditemukan, Billing mengembalikan tarif menggunakan success response envelope.
6. Jika tidak ditemukan, Billing mengembalikan HTTP 404 `ERR_ACTIVE_TARIFF_NOT_FOUND`.

Tidak boleh memilih tarif sekadar berdasarkan `created_at` terbaru. Penentuan tarif aktif harus mempertimbangkan `effective_from`, `effective_to`, dan lifecycle `is_active` setelah semantik `is_active` difinalisasi.

## 7.2 Read Tariff History — API-BIL-02

1. Dashboard mengirim request dengan `page` dan `limit`.
2. Billing memvalidasi parameter pagination dasar.
3. Billing mengambil tariff records untuk history dalam urutan waktu yang konsisten.
4. Response mengikuti envelope API yang telah ditentukan, dengan `data` berupa daftar tarif.
5. Endpoint hanya read; OPERATOR dan OWNER boleh mengakses.

Urutan sort default (misalnya `effective_from` descending) merupakan rekomendasi implementasi yang perlu ditetapkan dalam API Schema sebelum dianggap sebagai kontrak.

## 7.3 Create Tariff — API-BIL-03

1. OWNER mengirim request membuat tarif baru melalui Dashboard/API Gateway.
2. Billing memastikan caller memiliki role OWNER.
3. Billing melakukan validasi semua nominal tarif tidak negatif dan seluruh field wajib tersedia.
4. Billing memvalidasi effective date, interval tarif, dan konflik dengan tarif yang sudah ada.
5. Billing menyimpan record tarif baru dan menjaga histori tarif lama.
6. Pada effective date, tarif baru menjadi tarif yang berlaku sesuai aturan pukul 00.00 `Asia/Jakarta`.
7. Billing mengembalikan `TARIFF_CREATED` dengan ID dan effective timestamp sesuai response contract yang telah direkonsiliasi.

**PENDING:** API-BIL-03 yang sekarang belum mengirim `effectiveDate`/`effectiveFrom`, sementara business rule mewajibkan effective date. Mekanisme pembuatan tarif masa depan dan transisi `is_active` pada tengah malam belum didefinisikan pada API/ERD. Jangan mengimplementasikan auto activation/scheduler atau immediate activation tanpa keputusan dan pembaruan kontrak.

## 7.4 Tariff Snapshot saat Tap In

1. Core meminta konfigurasi tarif aktif untuk Tap In melalui `INT-BIL-01`.
2. Billing mengembalikan tariff ID dan semua komponen rate yang berlaku.
3. Core mengoordinasikan pembuatan sesi dengan Session Service menggunakan `tariffId` tersebut.
4. Session Service menyimpan `tariff_id` pada `charging_sessions`.
5. Nilai ekonomi tariff record yang telah digunakan sesi tidak boleh diedit. Sesi yang sudah berjalan tetap memakai tariff record yang sama meskipun konfigurasi baru dibuat.

Billing tidak mengubah `charging_sessions.tariff_id` dan tidak menulis snapshot ke tabel Session secara langsung.

## 7.5 Calculate Bill saat Tap Out

1. Orchestrator mengumpulkan `rental_started_at`, `end_time`, initial meter, final meter, dan tariff reference milik sesi.
2. Data meter dan waktu divalidasi sebelum kalkulasi.
3. Billing memuat tariff snapshot berdasarkan `tariffId` sesi, bukan mengambil tarif aktif terbaru.
4. Billing menghitung rental duration/minutes, energy delta, rental cost, energy cost, base cost, dan total cost.
5. Billing mengembalikan breakdown kepada orchestrator.
6. Orchestrator mengoordinasikan Card Service untuk charge dan Session Service untuk menyimpan hasil serta mengubah status sesuai alur bisnis.

**PENDING:** Tidak ada internal API calculation yang terdaftar saat ini. Kontrak transport/payload untuk langkah 1–5 harus diselesaikan sebelum cross-service implementation. Rumus perhitungan domain sudah ditentukan di General PRD; yang belum ditentukan adalah bentuk kontrak pemanggilannya.

## 7.6 Invalid Energy Measurement

Jika `initial_meter_wh` tidak tersedia, `final_meter_wh` tidak tersedia, reading invalid, meter reset, atau final reading lebih kecil daripada initial reading:

- Jangan mengganti nilai yang hilang dengan `0`.
- Jangan menghasilkan delta energi negatif.
- Jangan membulatkan atau menebak nilai meter.
- Jangan membuat energy cost dan total bill final dari data yang tidak dapat dipercaya.
- Return domain rejection/error yang dapat ditangani orchestrator.
- Tahan automatic billing/charge/session completion sampai pemeriksaan manual menyelesaikan masalah.

## 7.7 Session yang Tidak Dikenakan Tagihan

Billing calculation tidak boleh menghasilkan charge untuk:

- `CANCELLED_TIMEOUT`: seluruh biaya Rp0 dan tidak ada charge payment.
- `FORCE_CLOSED_ADMIN`: seluruh biaya dibebaskan dan tidak ada pemotongan saldo.

Penetapan/perubahan status sesi tetap tanggung jawab Session/Core. Billing hanya memastikan calculation use case tidak dipakai untuk membuat tagihan atas kondisi pengecualian tersebut.

---

# 8. Business Rules

| ID | Rule | Ketentuan | Source |
|---|---|---|---|
| BIL-BR-001 | Global tariff | Tarif bersifat global, bukan per station. | General PRD BR-14 / Section 10.4 |
| BIL-BR-002 | Tariff owner | Hanya OWNER boleh membuat tarif. OWNER dan OPERATOR boleh membaca. | API-BIL-01..03 |
| BIL-BR-003 | Configurable rates | Tarif berisi base fee, energy rate Rp/Wh, rental rate Rp/menit, minimum balance, dan PLN cost per kWh. | General PRD Section 10.4; ERD v0.4 |
| BIL-BR-004 | Effective date | Tarif baru berlaku pukul 00.00 `Asia/Jakarta` pada effective date; waktu disimpan UTC. | General PRD BR-14 |
| BIL-BR-005 | Session snapshot | Session menggunakan tariff ID pada saat Tap In. Perubahan tarif baru tidak mengubah sesi berjalan. | General PRD BR-14, BR-24 |
| BIL-BR-006 | Immutable economic values | Komponen harga pada tariff record yang sudah digunakan sesi tidak boleh diubah. | ERD v0.4 Review Notes |
| BIL-BR-007 | Integer currency | Base fee, energy rate, rental rate, minimum balance, PLN cost, dan seluruh output uang integer Rupiah. | General PRD BR-15 |
| BIL-BR-008 | Base fee | Base fee dihitung satu kali per session; dicatat pada Tap In, tetapi dibayar saat Tap Out. | General PRD BR-11 |
| BIL-BR-009 | Rental start | Rental dimulai ketika pintu pertama kali berhasil ditutup. | General PRD BR-07 |
| BIL-BR-010 | Rental rounding | Rental minutes = `CEILING(durationSeconds / 60)`. | General PRD BR-17 |
| BIL-BR-011 | Energy baseline | Initial meter diambil ketika relay benar-benar ON, bukan ketika Tap In. | General PRD BR-08/BR-09 |
| BIL-BR-012 | Energy delta | Energy session = final accumulated meter - initial accumulated meter. Meter tidak di-reset per sesi. | General PRD BR-10 |
| BIL-BR-013 | Energy cost rounding | Energi tidak dibulatkan sebelum perkalian. Fractional Rupiah hasil energy cost dibulatkan ke atas dengan CEILING. | General PRD BR-16 |
| BIL-BR-014 | Total cost | `TotalCost = BaseFee + EnergyCost + RentalCost`. | General PRD Section 10.2 |
| BIL-BR-015 | Meter invalid | Missing/invalid/reset/final<initial meter menahan automatic billing; jangan membuat biaya energi hasil tebakan. | General PRD BR-25; ERD Review Notes |
| BIL-BR-016 | No timeout charge | `CANCELLED_TIMEOUT` tidak menghasilkan charge. | General PRD BR-18 |
| BIL-BR-017 | No force-close charge | `FORCE_CLOSED_ADMIN` seluruh biaya dibebaskan. | General PRD BR-19 |
| BIL-BR-018 | No old tariff model | Time block, fee per time block, fee per kWh, overtime, max session duration, max daily fee bukan model tarif aktif. | ERD v0.4 Review Notes |
| BIL-BR-019 | No payment execution | Billing menghasilkan kalkulasi; Card Service melakukan debit/payment ledger. | General PRD Sections 6.2, 10.3 |
| BIL-BR-020 | No top-up/refund | TOPUP dan refund otomatis bukan fungsi Billing/CAZKA prototype. | General PRD BR-23 |

---

# 9. Functional Requirements

| ID | Requirement | Priority | Acceptance Criteria | Status |
|---|---|---|---|---|
| BIL-FR-001 | Get active tariff | Must | OWNER/OPERATOR dapat melihat tariff yang aktif; jika tidak ada, return `ERR_ACTIVE_TARIFF_NOT_FOUND` 404. | DISETUJUI dari API-BIL-01 |
| BIL-FR-002 | Get tariff history | Must | OWNER/OPERATOR dapat meminta riwayat dengan `page` dan `limit`; hasil memakai response envelope. | DISETUJUI dari API-BIL-02; sort/pagination metadata detail PENDING |
| BIL-FR-003 | Create tariff | Must | OWNER dapat membuat tariff record; OPERATOR ditolak 403. | DISETUJUI dari API-BIL-03 |
| BIL-FR-004 | Validate tariff values | Must | Semua nilai nominal wajib tidak negatif; invalid input menghasilkan `ERR_INVALID_TARIFF_VALUES`. | DISETUJUI; field detail perlu API reconciliation |
| BIL-FR-005 | Apply effective date | Must | Tarif berlaku mulai 00.00 Asia/Jakarta pada tanggal efektif yang ditentukan. | Business rule DISETUJUI; API field dan activation mechanism PENDING |
| BIL-FR-006 | Preserve tariff history | Must | Tarif lama tetap tersedia untuk history dan referensi sesi. Nilai komponen ekonomi yang telah digunakan tidak diedit. | DISETUJUI |
| BIL-FR-007 | Tariff snapshot resolution | Must | Calculator memuat tariff record berdasarkan `tariffId` sesi, bukan tarif aktif saat ini. | DISETUJUI |
| BIL-FR-008 | Calculate rental cost | Must | Rental duration dari `rental_started_at` ke `end_time`; minute dibulatkan CEILING. | DISETUJUI |
| BIL-FR-009 | Calculate energy cost | Must | Menggunakan final meter - initial meter; energy cost memakai CEILING tanpa pembulatan energi awal. | DISETUJUI |
| BIL-FR-010 | Calculate total bill | Must | Total sama dengan base + rental + energy cost; hasil Rupiah integer. | DISETUJUI |
| BIL-FR-011 | Reject invalid energy | Must | Missing/invalid/reset/final<initial tidak menghasilkan total bill/charge final; perlu manual inspection. | DISETUJUI |
| BIL-FR-012 | Enforce single active tariff | Must | Database constraint dan application transaction mencegah lebih dari satu tariff `is_active=true`. | ERD v0.4; lifecycle future-date PENDING |
| BIL-FR-013 | Provide tariff for Tap In | Must | Core dapat memperoleh tariff ID dan komponen rate melalui `INT-BIL-01`. | Fungsi DISETUJUI; detail contract PENDING |
| BIL-FR-014 | Provide calculation to orchestration | Must | Orchestrator dapat mengirim meter/time/tariff snapshot dan menerima billing breakdown. | Perlu kontrak internal tambahan; PENDING |
| BIL-FR-015 | PLN cost data availability | Should | `pln_cost_rp_per_kwh` tersedia untuk consumer Analytics. | DISETUJUI; formula rounding/write owner PENDING |
| BIL-FR-016 | Traceable operations | Must | Request ID, operation, outcome, actor/tariff/session context yang aman dicatat melalui Logback JSON. | DISETUJUI |

---

# 10. API Contract

## 10.1 General API Rules

- Public API selalu diakses melalui API Gateway.
- Base path, method, dan route endpoint di bawah mengikuti API Schema yang tersedia.
- JSON menggunakan `camelCase`; response envelope tidak diubah.
- Success envelope: `success`, `code`, `message`, `data`, `timestamp`.
- Error envelope: `success`, `code`, `message`, `errors`, `timestamp`.
- `X-Request-Id` diteruskan dan dikembalikan pada response header; jangan menambahkan Request ID ke JSON body tanpa kontrak.
- Timestamp response adalah ISO 8601 UTC. Effective date bisnis tetap diartikan sebagai tanggal lokal `Asia/Jakarta`.
- Semua nilai uang dalam response harus integer Rupiah setelah API Schema diperbarui. Jangan mengirim decimal/floating-point Rupiah.
- Error code lama dipertahankan kecuali ada approval perubahan.

## 10.2 API-BIL-01 — Get Active Tariff

| Atribut | Nilai |
|---|---|
| API ID | `API-BIL-01` |
| Visibility | Public API melalui API Gateway |
| Method | `GET` |
| Path | `/api/v1/tariffs/active` |
| Service | Billing Service |
| Access | OWNER, OPERATOR |
| Requirement | FR-DSH-07 |
| Purpose | Mengambil konfigurasi tarif yang sedang aktif berlaku saat ini. |
| Request | Tidak memiliki request body. |

**Success response:** envelope tetap sama. Data harus direkonsiliasi ke field tarif ERD v0.4 berikut: `id`, `name`, `baseFeeRp`, `energyRateRpPerWh`, `rentalRateRpPerMinute`, `minBalanceRequiredRp`, `plnCostRpPerKwh`, `effectiveFrom`. Nilai uang berupa integer.

**Error yang dicontohkan API Schema:**

| HTTP | Error code | Kondisi |
|---:|---|---|
| 404 | `ERR_ACTIVE_TARIFF_NOT_FOUND` | Belum ada tarif yang sedang aktif berlaku. |

API Schema pada endpoint ini hanya menampilkan contoh error 404. Penolakan autentikasi tetap mengikuti mekanisme keamanan global, tetapi status/error khusus endpoint tidak ditambah tanpa pembaruan schema.

**Reconciliation:** contoh API saat ini masih mengembalikan `baseFee`, `timeBlockMinutes`, `feePerTimeBlock`, `feePerKwh`, `maxSessionDurationMinutes`, `overtimeFeePerBlock`, dan `maxDailyFee`. Field lama tersebut tidak boleh dipakai sebagai model baru. Ganti sesuai ERD v0.4; jangan menambah/menghapus route.

## 10.3 API-BIL-02 — Get Tariff History

| Atribut | Nilai |
|---|---|
| API ID | `API-BIL-02` |
| Visibility | Public API melalui API Gateway |
| Method | `GET` |
| Path | `/api/v1/tariffs/history` |
| Service | Billing Service |
| Access | OWNER, OPERATOR |
| Requirement | FR-DSH-07, audit/history visibility |
| Purpose | Mengambil daftar riwayat perubahan tarif. |
| Query | `page`, `limit` sebagaimana contoh API Schema. |

Setiap item data menggunakan field tarif canonical ERD v0.4: `id`, `name`, `baseFeeRp`, `energyRateRpPerWh`, `rentalRateRpPerMinute`, `minBalanceRequiredRp`, `plnCostRpPerKwh`, `isActive`, `effectiveFrom`, `effectiveTo`, `createdBy`. `createdAt` dapat ditambahkan hanya jika API Schema diselaraskan dan disetujui.

**Error yang ditetapkan API Schema:**

| HTTP | Error code | Kondisi |
|---:|---|---|
| 401 | `ERR_UNAUTHORIZED` | Token tidak valid/tidak tersedia. |

**Reconciliation:** contoh API history juga masih menggunakan `feePerTimeBlock` dan `feePerKwh`; field tersebut harus diganti. Struktur metadata pagination selain query `page` dan `limit` belum dicontohkan pada API Schema, jadi jangan menambah object pagination baru sebelum disepakati.

## 10.4 API-BIL-03 — Create Tariff

| Atribut | Nilai |
|---|---|
| API ID | `API-BIL-03` |
| Visibility | Public API melalui API Gateway |
| Method | `POST` |
| Path | `/api/v1/tariffs` |
| Service | Billing Service |
| Access | OWNER saja |
| Requirement | FR-DSH-07, FR-DSH-08 |
| Purpose | Menyimpan skema tarif baru dan mempertahankan histori sebelumnya. |

**Canonical request fields yang perlu diselaraskan ke ERD v0.4:**

| Field | Tipe | Aturan |
|---|---|---|
| `name` | string | Wajib, maksimum 100 karakter sesuai kolom ERD. |
| `baseFeeRp` | integer | Wajib, `>= 0`. |
| `energyRateRpPerWh` | integer | Wajib, `>= 0`. |
| `rentalRateRpPerMinute` | integer | Wajib, `>= 0`. |
| `minBalanceRequiredRp` | integer | Wajib, `>= 0`. |
| `plnCostRpPerKwh` | integer | Wajib, `>= 0`. |
| `effectiveDate` | `YYYY-MM-DD` | **PENDING:** field usulan untuk memenuhi business rule midnight Asia/Jakarta; belum ada di API Schema. |

`effectiveDate` disarankan sebagai tanggal kalender `Asia/Jakarta`, bukan timestamp ambigu. Billing mengubah tanggal tersebut menjadi `effective_from` UTC yang ekuivalen dengan pukul 00.00 Asia/Jakarta. Penambahan field ini wajib disetujui dan ditulis pada API Schema sebelum dianggap kontrak final.

**Success response yang sudah dicontohkan API Schema:**

- `code`: `TARIFF_CREATED`.
- `data`: `id`, `name`, `isActive`, `effectiveFrom`.
- HTTP success status spesifik tidak ditegaskan dalam bagian source yang tersedia; pertahankan status yang telah disepakati pada API Schema dan jangan mengubahnya sepihak.

**Error yang ditetapkan API Schema:**

| HTTP | Error code | Kondisi |
|---:|---|---|
| 400 | `ERR_INVALID_TARIFF_VALUES` | Nilai tarif atau input tidak valid. Field error lama perlu disesuaikan ke model baru. |
| 403 | `ERR_FORBIDDEN_ROLE` | Caller bukan OWNER. |

**Reconciliation:** API Schema saat ini menampilkan pembuatan tarif yang langsung aktif dan tidak meminta effective date. Business rule yang disetujui menyatakan tarif baru berlaku pada pukul 00.00 Asia/Jakarta pada effective date. API, lifecycle logic, dan `is_active` transition harus direkonsiliasi. Jangan menganggap immediate activation sebagai aturan final.

## 10.5 Internal API dan Calculation Contract

| ID | Kapabilitas | Status |
|---|---|---|
| `INT-BIL-01` | Mendapatkan konfigurasi tarif aktif. | Terdaftar pada General PRD; request/response schema, transport, dan internal auth masih perlu dipastikan. |
| Internal billing calculation | Mengirim input snapshot sesi dan memperoleh billing breakdown. | Belum tercantum sebagai API ID pada katalog. PENDING; jangan mengarang nomor API atau route. |

Data minimum yang dibutuhkan perhitungan (konsep domain, bukan kontrak wire final):

- `sessionId` untuk correlation.
- `tariffId` yang diikat pada Tap In.
- `rentalStartedAt` dan `endTime`.
- `initialMeterWh` dan `finalMeterWh` beserta reading validity.
- `sessionStatus`/business context untuk memastikan sesi bukan `CANCELLED_TIMEOUT` atau `FORCE_CLOSED_ADMIN`.

Billing breakdown konseptual: `rentalDurationSeconds`, `rentalMinutes`, `totalEnergyWh`, `baseCostRp`, `rentalCostRp`, `energyCostRp`, `totalCostRp`. `estimatedPlnCostRp` tidak boleh diasumsikan sebagai hasil calculation final sebelum formula dan ownership-nya diputuskan.

---

# 11. MQTT Contract

<badge color="secondary">NOT APPLICABLE</badge>

Billing Service tidak subscribe atau publish MQTT. Semua komunikasi perangkat dengan backend dilakukan melalui `telemetry-service`/`core-service` pada topic MQTT yang sudah ditetapkan. Billing menerima input domain dari orchestrator melalui kontrak internal, bukan dari ESP32 secara langsung.

Billing Service tidak boleh ditambahkan MQTT client atau AWS IoT Core policy untuk kebutuhan ini tanpa perubahan arsitektur yang disetujui.

---

# 12. Data Model dan Persistence

## 12.1 Tabel `tariff_configs`

Billing Service memiliki satu tabel sesuai ERD v0.4.

| Field | PostgreSQL type | Nullability/default | Keterangan |
|---|---|---|---|
| `id` | `uuid` | PK | ID tarif. |
| `name` | `varchar(100)` | NOT NULL | Nama tarif. |
| `base_fee_rp` | `bigint` | NOT NULL, default `0` | Base fee integer Rupiah. |
| `energy_rate_rp_per_wh` | `bigint` | NOT NULL | Tarif energi Rupiah per Wh. |
| `rental_rate_rp_per_minute` | `bigint` | NOT NULL | Tarif rental Rupiah per menit. |
| `min_balance_required_rp` | `bigint` | NOT NULL | Minimum balance yang diperiksa oleh Card/Core saat Tap In. |
| `pln_cost_rp_per_kwh` | `bigint` | NOT NULL | Nilai PLN per kWh untuk kebutuhan estimasi biaya/margin. |
| `is_active` | `boolean` | NOT NULL, default `true` | Flag status aktif; semantik future schedule perlu ditutup. |
| `effective_from` | `timestamptz` | NOT NULL | Waktu mulai berlaku; midnight `Asia/Jakarta` yang disimpan UTC. |
| `effective_to` | `timestamptz` | NULL | Akhir masa berlaku; harus lebih besar dari `effective_from` jika terisi. |
| `created_by` | `uuid` | NOT NULL | Logical reference ke `auth-service.users.id`, tanpa FK lintas-service. |
| `created_at` | `timestamptz` | NOT NULL, default `now()` | Waktu record dibuat. |

## 12.2 Index dan Constraint

Constraint yang harus dibuat melalui manual SQL:

1. Partial unique index maksimal satu record `is_active = TRUE`.
2. Check non-negative untuk `base_fee_rp`, `energy_rate_rp_per_wh`, `rental_rate_rp_per_minute`, `min_balance_required_rp`, `pln_cost_rp_per_kwh`.
3. Check `effective_to IS NULL OR effective_to > effective_from`.
4. Index pencarian tarif aktif/history berdasarkan status dan effective date sebagaimana ERD.

Contoh referensi constraint (bukan migration yang dijalankan otomatis):

```sql
CREATE UNIQUE INDEX uq_tariff_configs_one_active
    ON tariff_configs ((1))
    WHERE is_active = TRUE;

ALTER TABLE tariff_configs
    ADD CONSTRAINT ck_tariff_configs_nonnegative_values
    CHECK (
        base_fee_rp >= 0
        AND energy_rate_rp_per_wh >= 0
        AND rental_rate_rp_per_minute >= 0
        AND min_balance_required_rp >= 0
        AND pln_cost_rp_per_kwh >= 0
    );

ALTER TABLE tariff_configs
    ADD CONSTRAINT ck_tariff_configs_effective_range
    CHECK (effective_to IS NULL OR effective_to > effective_from);
```

## 12.3 Immutability dan History

- Tarif bersifat versioned; jangan mengedit rate/name pada record yang sudah digunakan sebagai tariff snapshot oleh sesi.
- Record lama harus tetap bisa dibaca untuk histori dan perhitungan/review sesi lama.
- Penutupan effective interval dapat memerlukan perubahan lifecycle fields `effective_to`/`is_active`. Nilai ekonomi yang digunakan sesi harus immutable. Ketentuan perubahan lifecycle field harus ditulis jelas dan atomik.
- Jangan menghapus record tariff yang direferensikan oleh `charging_sessions.tariff_id`.
- Tidak ada endpoint delete tariff dalam API Schema.

## 12.4 Ownership dan Cross-Service References

`tariff_configs.created_by` merupakan logical UUID reference ke Auth Service. Billing tidak membuat FK ke `users` dan tidak query tabel Auth. Identitas pembuat diambil dari principal/security context yang diteruskan oleh jalur API yang tervalidasi.

`charging_sessions.tariff_id` merupakan logical reference dari Session Service ke Billing Service. Billing tidak membuat FK lintas ownership dan Session tidak membaca `tariff_configs` langsung; pengambilan tarif harus melalui API/contract resmi.

## 12.5 Manual SQL Migration

- Migration disimpan di repository `billing-service`, misalnya `src/main/resources/db/manual/`.
- Usulan nama awal: `001__create_tariff_configs.sql`, lalu file terurut berikutnya untuk index/constraint bila perlu. Nomor sebenarnya harus menyesuaikan histori manual SQL yang telah ada di repository.
- Script memiliki tujuan, pre-check, forward SQL, post-check/validation query, dampak data, dan rollback/recovery notes.
- Script direview dan dieksekusi manual oleh operator yang memiliki otorisasi database; jangan dijalankan oleh aplikasi saat startup.
- Semua script dijalankan pada satu database PostgreSQL `cazka`, dengan credential dan privilege yang diberikan melalui mekanisme central configuration yang disetujui.
- `spring.jpa.hibernate.ddl-auto: validate`; tidak menggunakan `update`, `create`, `create-drop`, Flyway, atau Liquibase.
- Simpan catatan eksekusi migration: file, checksum/revision, waktu, executor, hasil pre/post check, dan recovery jika ada.

---

# 13. Engineering Implementation Convention — Wajib

## 13.1 Package/Folder Structure

Usulan struktur untuk repository `billing-service`:

```text
billing-service/
├── pom.xml
├── mvnw
├── mvnw.cmd
├── README.md
└── src/
    ├── main/
    │   ├── java/com/cazka/billing/
    │   │   ├── BillingServiceApplication.java
    │   │   ├── config/
    │   │   │   ├── SecurityConfig.java
    │   │   │   ├── PersistenceConfig.java
    │   │   │   └── ObservabilityConfig.java
    │   │   ├── common/
    │   │   │   ├── exception/
    │   │   │   ├── logging/
    │   │   │   └── web/
    │   │   ├── tariff/
    │   │   │   ├── api/
    │   │   │   │   ├── TariffController.java
    │   │   │   │   ├── dto/
    │   │   │   │   └── mapper/
    │   │   │   ├── application/
    │   │   │   │   ├── CreateTariffUseCase.java
    │   │   │   │   ├── GetActiveTariffUseCase.java
    │   │   │   │   └── GetTariffHistoryUseCase.java
    │   │   │   ├── domain/
    │   │   │   │   ├── model/
    │   │   │   │   ├── port/
    │   │   │   │   └── policy/
    │   │   │   └── infrastructure/
    │   │   │       └── persistence/
    │   │   │           ├── entity/
    │   │   │           ├── repository/
    │   │   │           └── mapper/
    │   │   ├── pricing/
    │   │   │   ├── application/
    │   │   │   │   └── CalculateSessionBillUseCase.java
    │   │   │   └── domain/
    │   │   │       ├── model/
    │   │   │       ├── service/
    │   │   │       └── exception/
    │   │   └── integration/
    │   │       └── core/
    │   └── resources/
    │       ├── application.yml
    │       ├── logback-spring.xml
    │       └── db/manual/
    └── test/
        └── java/com/cazka/billing/
            ├── tariff/
            ├── pricing/
            ├── integration/
            └── contract/
```

Keterangan:

- `tariff/api`: HTTP controllers, request/response DTO class, request validation, response mapper.
- `tariff/application`: orchestration use case untuk create/read tariff.
- `tariff/domain`: domain tariff, effective-date rules, repository port, invariants.
- `tariff/infrastructure/persistence`: JPA entity, Spring Data repository, adapter, persistence mapper.
- `pricing/application`: use case untuk kalkulasi sesi; cara pemanggilan antar-service tetap menunggu kontrak internal disetujui.
- `pricing/domain`: formula dan validasi input meter/waktu; tidak bergantung pada Spring/JPA/HTTP.
- `integration/core`: adapter untuk internal contract jika/ketika contract disahkan.
- `common`: hanya komponen lintas fitur yang benar-benar reusable dalam Billing Service.

## 13.2 Class/Module Responsibilities

| Class/module | Tanggung jawab | Boleh bergantung pada | Tidak boleh dilakukan |
|---|---|---|---|
| `TariffController` | Menangani route API-BIL-01/02/03, security boundary, DTO mapping. | Application use cases, API DTO. | Menjalankan SQL, menghitung biaya langsung, atau menulis entity ke response. |
| `CreateTariffRequest` | Request DTO class untuk create tariff. | Bean Validation. | Mengandung entity JPA atau logic database. |
| `TariffResponse` | Representasi tarif untuk public response. | Java class biasa. | Menggunakan Java `record` atau membocorkan internal entity. |
| `TariffMapper` | Mapping domain/entity ke request/response mapping bila sesuai. | DTO/domain/entity interfaces. | Mengubah business calculation. |
| `CreateTariffUseCase` | Validasi bisnis dan penyimpanan tariff record baru. | Domain model, repository port, clock. | Mengakses `charging_sessions` atau `users` table. |
| `GetActiveTariffUseCase` | Mengambil tariff yang berlaku saat request. | Tariff repository/domain policy. | Memilih tariff berdasarkan createdAt terbaru tanpa effective-date validation. |
| `GetTariffHistoryUseCase` | Mengambil histori tarif dengan pagination. | Tariff repository port. | Mengubah atau menghapus histori. |
| `Tariff` | Domain model tariff dan invariant nilai/effective interval. | Java domain types. | Bergantung pada Spring/JPA. |
| `TariffRepository` | Domain/application outbound port untuk persistence. | Domain model/page abstraction. | Membuka Spring Data/JPA ke domain. |
| `TariffRepositoryAdapter` | Implementasi persistence port. | Spring Data JPA, entity mapper. | Menambahkan business rules di luar transaction persistence. |
| `TariffJpaEntity` | Mapping table `tariff_configs`. | JPA/Hibernate. | Dipakai langsung oleh controller. |
| `CalculateSessionBillUseCase` | Memvalidasi input snapshot dan memanggil pricing domain service. | Tariff repository/use case port, pricing domain. | Mengambil data sesi langsung dari Session DB atau mengurangi saldo kartu. |
| `TariffCalculationService` | Pure calculation base/rental/energy/total. | Immutable input/output domain objects, `BigDecimal`, clock not required for formula. | Menggunakan `float`/`double` atau query database. |
| `BillingBreakdown` | Output perhitungan domain. | Primitive/value types. | Mengubah status sesi atau wallet transaction. |

Nama class adalah baseline desain yang direkomendasikan; perubahan naming harus menjaga tanggung jawab dan dependency rule, bukan menambah layer tanpa kebutuhan.

## 13.3 Design Patterns yang Dipakai

| Pattern | Lokasi | Alasan | Batas |
|---|---|---|---|
| Lightweight Hexagonal Architecture | Tiap feature | Memisahkan core business rules dari HTTP/JPA. | Tidak perlu membuat abstraction untuk setiap class. |
| Repository | Tariff persistence | Memisahkan domain/application dari Spring Data JPA. | Hanya untuk `tariff_configs`; tidak menjadi generic repository framework. |
| Adapter | JPA adapter dan internal API adapter bila contract tersedia | Menjembatani port domain dengan teknologi eksternal. | Tidak menambahkan HTTP adapter calculation sebelum contract disetujui. |
| DTO + Mapper | Public API | Memisahkan external contract dari persistence/domain model. | Semua DTO class biasa, bukan `record`. |
| Domain Service / Strategy-like calculator | Pricing domain | Mengisolasi formula perhitungan yang deterministic. | Tidak perlu Strategy interface jika hanya ada satu formula. |
| Dependency Injection | Spring application | Mengelola dependency melalui constructor injection. | Hindari field injection. |

## 13.4 Coding Style dan Naming

Ikuti Global Convention General & Engineering PRD v1.1 Section 21.4:

- Java 25; formatting dengan Google Java Format melalui Spotless.
- Package lowercase, class/interface PascalCase, method/variable camelCase, constant UPPER_SNAKE_CASE.
- Constructor injection; tidak menggunakan field injection.
- Java request/response DTO menggunakan class biasa dengan private fields, constructor/accessors, dan Bean Validation annotations sesuai kebutuhan.
- JPA Entity adalah class biasa dan tidak menjadi API payload.
- Gunakan `Long`/`long` untuk integer Rupiah yang disimpan `BIGINT`; gunakan `BigDecimal` untuk meter precision dan intermediate money calculation.
- Dilarang `float`/`double` untuk seluruh perhitungan uang atau energy cost.
- Hindari `null` yang tidak terdefinisi; bedakan absent meter snapshot dengan angka 0.
- Tidak menggunakan Lombok secara berlebihan; DTO class tetap jelas eksplisit.

## 13.5 DTO, Domain Model, Entity, dan Mapper

### Request/Response DTO

- `CreateTariffRequest`: class, berisi `name`, `baseFeeRp`, `energyRateRpPerWh`, `rentalRateRpPerMinute`, `minBalanceRequiredRp`, `plnCostRpPerKwh`, dan `effectiveDate` hanya setelah field tersebut disetujui di API Schema.
- `TariffResponse`: class yang memuat tarif aktif.
- `TariffHistoryItemResponse`: class yang memuat item history.
- `BillingCalculationRequest/Response`: tidak boleh dianggap public/internal API final sebelum kontrak calculation disetujui. Bila DTO internal dibuat untuk use case lokal, gunakan class biasa.

### Domain Model

`Tariff` memuat nilai tarif sebagai integer Rupiah, effective interval, active flag, creator ID dan created timestamp.

`BillingInput`/`SessionBillingInput` memuat session reference, tariff snapshot ID/object, rental start/end, meter baseline dan meter final yang telah tervalidasi.

`BillingBreakdown` memuat integer Rupiah output serta durasi/energi yang dapat ditelusuri.

### Persistence Entity

`TariffJpaEntity` memetakan `tariff_configs` secara eksplisit. Entity tidak dipakai sebagai request/response API dan tidak dikirim ke Core/Session secara langsung.

### Mapper

Gunakan manual mapper untuk domain/entity/DTO mapping. MapStruct tidak wajib untuk satu tabel sederhana; dapat dipertimbangkan jika mapping bertambah banyak dan berulang.

---

# 14. Data Access dan Transaction Boundary

## 14.1 Tariff Create Transaction

Pembuatan tarif dan perubahan lifecycle tariff record harus berlangsung dalam satu transaksi Billing Service. Proses minimal:

1. Validasi OWNER dilakukan sebelum use case mutasi dilanjutkan.
2. Validasi input nominal dan effective date.
3. Lock/serialize operasi tarif aktif agar concurrent create tidak menghasilkan dua active tariff.
4. Verifikasi interval efektif yang bertabrakan.
5. Tulis tariff record baru dan lifecycle transition yang memang sudah disetujui.
6. Commit transaksi.
7. Unique partial index tetap menjadi guard database terakhir.

**Catatan:** urutan transisi saat ada future-dated tariff belum final karena field `effectiveDate` dan activation mechanism masih PENDING. Jangan menetapkan transaction logic yang menonaktifkan tarif berjalan pada saat request create jika tanggal efektifnya masih di masa depan.

## 14.2 Tariff Read Transaction

Read active/history adalah operasi read-only. Gunakan read-only transaction bila sesuai. Active lookup harus mempertimbangkan interval effective date dan definisi `is_active` final.

## 14.3 Pricing Calculation

Kalkulasi merupakan proses deterministic dan tidak menulis tabel domain lain. Kalkulasi harus menggunakan tariff snapshot yang terikat pada sesi. Tidak boleh mengambil active tariff terbaru untuk sesi yang sedang berjalan.

## 14.4 Idempotency dan Concurrency

- API-BIL-03 belum memiliki idempotency key pada contoh API Schema. Duplicate-submit handling untuk create tariff perlu diputuskan; jangan mengarang field/header baru.
- Partial unique index `uq_tariff_configs_one_active` menjadi guard untuk maksimal satu row `is_active=true`.
- Transisi effective date harus atomik dan tidak boleh menciptakan gap/overlap tarif yang tidak disengaja.
- Tidak ada transaksi database lintas-service.
- Billing tidak melakukan debit/pembayaran; idempotency payment berada di Card Service dan orkestrasi Core.

---

# 15. Security dan Privacy Requirements

| ID | Requirement | Verifikasi |
|---|---|---|
| BIL-SEC-001 | API-BIL-01/02 mengizinkan OWNER/OPERATOR; API-BIL-03 hanya OWNER. | API authorization tests. |
| BIL-SEC-002 | Backend melakukan authorization; frontend menu hiding bukan security control. | Negative authorization tests. |
| BIL-SEC-003 | `created_by` berasal dari authenticated principal, tidak dipercaya dari body client. | Integration test dan code review. |
| BIL-SEC-004 | Billing hanya menggunakan database role dengan privilege tabel miliknya setelah role/GRANT ditetapkan. | Database permission test. |
| BIL-SEC-005 | Billing menerima database/application secret melalui Spring Cloud Config. Tidak ada direct AWS Secrets Manager SDK/permission atau per-service secret injection. | Config/security review. |
| BIL-SEC-006 | Secret, password, token, AWS credential, dan database connection string sensitif tidak dicatat pada logs. | Log inspection test. |
| BIL-SEC-007 | API tidak mengungkap SQL, stack trace, secret, atau detail internal. | Error contract tests. |
| BIL-SEC-008 | Semua request mempertahankan Request ID dan tracing context tanpa memasukkan data sensitif. | Correlation/log test. |
| BIL-SEC-009 | Tariff create/update history tidak dapat dimanipulasi oleh OPERATOR. | Role negative test. |
| BIL-SEC-010 | Internal billing calculation hanya menerima caller/service identity melalui mekanisme internal yang disetujui. | Menunggu finalisasi internal contract/auth. |

---

# 16. Error Handling, Resilience, dan Recovery

## 16.1 Error Mapping

| Error code | HTTP | Kondisi | Expected response |
|---|---:|---|---|
| `ERR_ACTIVE_TARIFF_NOT_FOUND` | 404 | Tidak ada tarif aktif berlaku. | Error envelope, `errors: null`. |
| `ERR_UNAUTHORIZED` | 401 | Token tidak valid/tidak tersedia pada endpoint yang protected. | Error envelope. |
| `ERR_INVALID_TARIFF_VALUES` | 400 | Satu atau lebih nilai tarif invalid/non-negatif tidak terpenuhi atau effective input invalid. | Error envelope dengan field issue; nama field harus mengikuti API Schema yang diperbarui. |
| `ERR_FORBIDDEN_ROLE` | 403 | OPERATOR/non-OWNER mencoba membuat tariff. | Error envelope. |
| Internal invalid energy rejection | PENDING contract code | Meter snapshot missing/invalid/reset/final<initial. | Ditangani sebagai domain rejection; error code wire belum disepakati. |
| Internal tariff snapshot not found | PENDING contract code | Tariff ID dari sesi tidak ditemukan. | Jangan fallback diam-diam ke tariff aktif. |

## 16.2 Retry dan Timeout

- Connect timeout dan response/read timeout diatur melalui Spring Cloud Config/YAML, bukan hard-coded.
- Retry maksimal awal 3 percobaan dengan exponential backoff hanya untuk transient failure, sesuai General PRD.
- Jangan retry validation errors atau business rejection.
- Read retry untuk GET dapat dilakukan hanya untuk transient failure yang aman.
- POST create tariff tidak boleh di-retry secara membabi buta tanpa idempotency contract karena dapat menghasilkan record tarif duplikat.
- Jika database tidak tersedia, Billing menolak operasi dan tidak memberikan tarif/cache stale sebagai current active tariff kecuali cache policy disetujui secara eksplisit.

## 16.3 Recovery

- Jika Billing Service restart, tariff records tetap berasal dari PostgreSQL `cazka`.
- Jika konfigurasi Config Server tidak tersedia saat startup, perilaku readiness/retry mengikuti global config convention; jangan menggunakan secret fallback yang hard-coded.
- Jika record tariff tidak konsisten (lebih dari satu aktif/interval tumpang tindih), fail closed dan minta pemeriksaan manual; jangan memilih secara arbitrer.
- Jika calculation input tidak valid, tidak menghasilkan total final dan tidak trigger charge.
- Jika orchestrator kehilangan response setelah calculation, pemanggilan ulang perhitungan harus deterministic untuk input dan `tariffId` yang sama; no payment mutation occurs within Billing.

---

# 17. Logging, Audit, dan Observability

## 17.1 Logging Implementation

- Logging wajib menggunakan Logback sebagai implementation dan SLF4J sebagai API.
- Konfigurasi disimpan dalam `src/main/resources/logback-spring.xml`.
- Structured JSON output menggunakan encoder yang kompatibel dengan Logback; dependency version dipin dan diverifikasi.
- MDC digunakan untuk `requestId`, `traceId`, `spanId`, dan correlation identifiers yang tersedia.
- Global schema mengikuti General & Engineering PRD v1.1 Section 21.10.

## 17.2 Billing Operation Log Map

| Operation | Normal level | Rejection/failure level | Context fields aman |
|---|---|---|---|
| `TARIFF_ACTIVE_LOOKUP` | INFO | WARN untuk tariff not found; ERROR untuk infrastructure failure | requestId, actorUserId, operation, outcome, tariffId bila ditemukan, durationMs |
| `TARIFF_HISTORY_QUERY` | INFO/DEBUG sesuai volume | WARN untuk invalid query; ERROR untuk database failure | requestId, actorUserId, page, limit, resultCount, durationMs |
| `TARIFF_CREATE` | INFO | WARN untuk validation/forbidden; ERROR untuk unexpected persistence failure | requestId, actorUserId, tariffId, effectiveFrom, outcome, errorCode |
| `TARIFF_EFFECTIVE_TRANSITION` | PENDING | PENDING | tariffId, transition timestamp, outcome; hanya berlaku jika activation mechanism disetujui |
| `SESSION_BILL_CALCULATION` | INFO | WARN untuk invalid meter/domain rejection; ERROR untuk unexpected failure | requestId/traceId, sessionId, tariffId, rentalDurationSeconds, energyWh if valid, outcome, durationMs |
| `CONFIGURATION_LOAD` | INFO tanpa secret value | ERROR jika configuration bootstrap gagal | service, config source status, property group name; jangan tulis secret |

Jangan log entire request DTO, bearer token, username/password database, tariff secret, atau raw meter/client payload yang tidak diperlukan. Nominal hasil bill dapat dicatat hanya jika kebutuhan observability disetujui; default aman adalah mencatat tariff/session identifiers dan outcome tanpa menyalin semua field finansial.

## 17.3 Audit dan History

- `tariff_configs` menyediakan histori versi tarif melalui record baru, `created_by`, `created_at`, effective interval.
- Jangan menulis langsung ke `auth_audit_logs` atau `registry_audit_logs`; kedua tabel dimiliki service lain.
- Tidak ada tabel audit Billing terpisah pada ERD v0.4. Penambahan audit table/event tidak boleh diasumsikan.
- Jika audit tarif memerlukan event selain row history, kebutuhan itu harus ditentukan melalui perubahan ERD/API dan approval.

## 17.4 Metrics

Metric yang disarankan (nama akhir mengikuti convention instrumentation):

- Counter jumlah active tariff lookup dan hasil `found/not_found`.
- Counter create tariff success/rejected.
- Timer durasi active lookup/history/create.
- Counter billing calculation success/rejected/invalid-energy.
- Timer durasi calculation.
- Gauge/health untuk status database connection pool dan Config Client readiness yang relevan.

Jangan memakai `tariffId`, `sessionId`, `userId`, atau nilai uang sebagai high-cardinality metric labels.

## 17.5 Tracing

- HTTP spans membawa `X-Request-Id`, `traceId`, `spanId` sesuai instrumentation global.
- Internal call ke Core/Session/Analytics bila kelak ditetapkan harus meneruskan W3C trace context.
- Backend observability menggunakan Amazon CloudWatch Logs, CloudWatch Metrics, AWS X-Ray melalui CloudWatch Transaction Search, dan CloudWatch Agent sebagai collector.
- Target latency, alert threshold, dan SLO belum ditentukan.

---

# 18. Configuration dan Single Runtime Environment

## 18.1 Konfigurasi Aplikasi

`billing-service` menggunakan:

- `server.port: 8084`
- `spring.application.name: billing-service`
- `spring.threads.virtual.enabled: true`
- PostgreSQL URL menggunakan `CAZKA_POSTGRES_HOST`, `CAZKA_POSTGRES_PORT`, `CAZKA_POSTGRES_DATABASE`.
- Username/password database berasal dari secret properties resolved oleh Spring Cloud Config.
- HikariCP `maximum-pool-size: 15`, `minimum-idle: 5`, `connection-timeout: 2000` ms.
- Hibernate `ddl-auto: validate`.
- YAML saja; tidak menggunakan `application.properties`.

Contoh bentuk YAML (nilai secret sengaja tidak ditulis):

```yaml
server:
  port: 8084

spring:
  application:
    name: billing-service
  threads:
    virtual:
      enabled: true
  datasource:
    url: jdbc:postgresql://${CAZKA_POSTGRES_HOST:localhost}:${CAZKA_POSTGRES_PORT:5432}/${CAZKA_POSTGRES_DATABASE:cazka}
    username: ${CAZKA_POSTGRES_USERNAME}
    password: ${CAZKA_POSTGRES_PASSWORD}
    hikari:
      maximum-pool-size: 15
      minimum-idle: 5
      connection-timeout: 2000
  jpa:
    hibernate:
      ddl-auto: validate
```

Snippet ini menunjukkan bentuk konfigurasi, bukan penetapan lokasi Git Config Repository atau URI Config Server. Detail Config Server endpoint/port dan autentikasi Config Client tetap mengikuti item PENDING General & Engineering PRD. Tidak boleh menambahkan DB username/password plaintext atau fallback default credential ke Git YAML.

## 18.2 Single Runtime Environment

Satu-satunya runtime environment prototype adalah `development`. Developer dapat menjalankan aplikasi lokal menggunakan konfigurasi runtime yang sama/override lokal tanpa menciptakan environment runtime baru. Automated test memakai Testcontainers/disposable DB dan credential test terisolasi, bukan runtime environment `test` terpisah.

## 18.3 Konfigurasi yang Tidak Relevan

- AWS IoT Core endpoint, MQTT port, IoT policy, ESP32 certificates: `NOT APPLICABLE` untuk Billing karena Billing tidak terhubung langsung ke AWS IoT Core.
- Billing tidak membutuhkan direct AWS Secrets Manager SDK/permission.
- Tarif bisnis tidak disimpan sebagai secret YAML; tarif merupakan data domain dalam `tariff_configs` dan dikelola melalui API.

---

# 19. Non-Functional Requirements

| ID | Kategori | Requirement | Verifikasi |
|---|---|---|---|
| BIL-NFR-001 | Correctness | Hasil kalkulasi harus konsisten dengan rumus billing resmi. | Unit test boundary/rounding. |
| BIL-NFR-002 | Financial integrity | Semua nominal Rupiah integer; tidak menggunakan floating point. | Static/code review dan test. |
| BIL-NFR-003 | Snapshot integrity | Sesi lama tetap menggunakan tarif snapshot yang sama. | Integration test tariff update. |
| BIL-NFR-004 | Data integrity | Maksimal satu tariff row aktif dan effective range valid. | Database constraint test. |
| BIL-NFR-005 | Security | Create tariff hanya OWNER. | Authorization test. |
| BIL-NFR-006 | Traceability | Request ID, trace context, tariff ID, dan session ID dapat ditelusuri tanpa membocorkan secret. | Log/trace inspection. |
| BIL-NFR-007 | Maintainability | Tarif/timeout/connection properties dikelola melalui Config Server/YAML sesuai ownership. | Configuration test. |
| BIL-NFR-008 | Recovery | Service restart tidak menghilangkan tariff history. | Restart/readback test. |
| BIL-NFR-009 | Performance | Target response time dan throughput belum ditentukan. | PENDING; ukur baseline prototype. |
| BIL-NFR-010 | Availability | Target availability/RTO/RPO belum ditentukan. | PENDING pada General PRD. |

---

# 20. Testing Strategy dan Test Matrix

Testing menggunakan standar CAZKA:

- Unit test: JUnit 5 + Mockito.
- Integration test: Spring Boot Test + Testcontainers.
- API contract test: berdasarkan API Schema yang telah direkonsiliasi.
- Database test: PostgreSQL 18-compatible Testcontainers; tidak menggunakan database production.
- Test currency: integer Rupiah; meter input menggunakan BigDecimal sesuai precision ERD.
- Test secret/config: credential khusus testing dan konfigurasi terisolasi; jangan memakai secret production.

## 20.1 Unit Test

| Test ID | Skenario | Expected Result |
|---|---|---|
| BIL-UT-001 | Base fee = 0. | Base cost `0`. |
| BIL-UT-002 | Rental duration 0 detik. | Rental minute sesuai `CEILING(0/60)` yaitu `0`. |
| BIL-UT-003 | Rental duration 1 detik. | Rental minute `1`. |
| BIL-UT-004 | Rental duration 60 detik. | Rental minute `1`. |
| BIL-UT-005 | Rental duration 61 detik. | Rental minute `2`. |
| BIL-UT-006 | Energy delta tepat 0 Wh dengan snapshot valid. | Energy cost `0`. |
| BIL-UT-007 | Energy delta pecahan Wh dengan tarif integer. | Energi tidak dibulatkan dahulu; hasil Rupiah dibulatkan CEILING. |
| BIL-UT-008 | Energy product menghasilkan fractional Rupiah. | `energyCostRp` dibulatkan ke atas. |
| BIL-UT-009 | Total bill komponennya valid. | Total = base + rental + energy. |
| BIL-UT-010 | Final meter < initial meter. | Calculation rejected; tidak menghasilkan total bill. |
| BIL-UT-011 | Initial meter null. | Calculation rejected; tidak dianggap 0 Wh. |
| BIL-UT-012 | Final meter null. | Calculation rejected; tidak dianggap 0 Wh. |
| BIL-UT-013 | Meter data marked invalid/reset. | Calculation rejected. |
| BIL-UT-014 | Input tariff dengan salah satu rate negatif. | Create rejected `ERR_INVALID_TARIFF_VALUES`. |
| BIL-UT-015 | Tariff reference sesi menunjuk old tariff meskipun new active tariff tersedia. | Old tariff digunakan. |
| BIL-UT-016 | Session status `CANCELLED_TIMEOUT`. | Tidak dibuat bill/charge. |
| BIL-UT-017 | Session status `FORCE_CLOSED_ADMIN`. | Tidak dibuat bill/charge. |
| BIL-UT-018 | Effective date tengah malam `Asia/Jakarta`. | Nilai Instant sama dengan UTC timestamp ekuivalen; tidak bergeser timezone. |
| BIL-UT-019 | `effective_to` sama dengan atau lebih awal dari `effective_from`. | Tariff validation rejected. |
| BIL-UT-020 | Large Wh x rate. | BigDecimal intermediate dipakai; overflow tidak menghasilkan silent wraparound. |

## 20.2 Integration Test

| Test ID | Skenario | Expected Result |
|---|---|---|
| BIL-IT-001 | GET active dengan satu tarif berlaku. | 200 success dan canonical response fields setelah API schema diperbarui. |
| BIL-IT-002 | GET active tanpa tarif berlaku. | 404 `ERR_ACTIVE_TARIFF_NOT_FOUND`. |
| BIL-IT-003 | GET history page/limit valid. | Riwayat sesuai filter/page. |
| BIL-IT-004 | POST create dari OWNER dengan valid values. | Tariff record tersimpan dan response `TARIFF_CREATED`. |
| BIL-IT-005 | POST create dari OPERATOR. | 403 `ERR_FORBIDDEN_ROLE`. |
| BIL-IT-006 | POST create dengan nilai negatif. | 400 `ERR_INVALID_TARIFF_VALUES`; tidak ada row baru. |
| BIL-IT-007 | Dua create berkompetisi menjadikan row aktif. | Unique index/transaction mencegah lebih dari satu active tariff. |
| BIL-IT-008 | New tariff created with future effective date. | Expected transition belum dapat disertifikasi sebelum activation mechanism disetujui; tandai pending test case. |
| BIL-IT-009 | Old tariff sudah direferensikan session, create tariff baru. | Nilai ekonomi old tariff tidak berubah dan tetap dapat dibaca. |
| BIL-IT-010 | Invalid meter calculation via internal application use case. | Error/domain rejection; tidak ada direct DB mutation ke Session/Card. |
| BIL-IT-011 | Database unavailable. | Request gagal secara terkendali; tidak mengembalikan tariff stale sebagai current active tanpa policy. |
| BIL-IT-012 | Service startup dengan Hibernate validate. | Aplikasi gagal startup bila schema Billing tidak sesuai; tidak mengubah schema otomatis. |
| BIL-IT-013 | Service mengakses database. | Hanya tabel `tariff_configs` yang diakses sesuai role/grant yang kelak disetujui. |
| BIL-IT-014 | Request ID dari Gateway diteruskan. | Request ID sama muncul pada log/trace Billing. |
| BIL-IT-015 | Log pada create tariff dan invalid energy. | JSON valid; tidak memuat secret atau seluruh request DTO. |

## 20.3 API Contract Test

- Pertahankan `API-BIL-01 GET /api/v1/tariffs/active`.
- Pertahankan `API-BIL-02 GET /api/v1/tariffs/history`.
- Pertahankan `API-BIL-03 POST /api/v1/tariffs`.
- Pertahankan role OWNER/OPERATOR dan OWNER-only sesuai endpoint.
- Pertahankan response envelope `success`, `code`, `message`, `data`/`errors`, `timestamp`.
- Pastikan field lama time block/kWh/overtime/max daily sudah tidak aktif setelah API Schema diperbarui.
- Pastikan field rate baru memakai integer Rupiah dan effective date semantics yang disepakati.
- Jangan menulis contract test calculation internal sebelum API ID/contract disetujui.

## 20.4 Test Folder

```text
src/test/java/com/cazka/billing/
├── tariff/
│   ├── api/
│   ├── application/
│   ├── domain/
│   └── infrastructure/
├── pricing/
│   ├── application/
│   └── domain/
├── integration/
└── contract/
```

Gunakan fixture tarif deterministik dan `Clock` yang dapat dikendalikan untuk menguji effective date. Hindari bergantung pada waktu sistem real dalam unit test.

---

# 21. Acceptance Criteria dan Definition of Done

Billing Service PRD/implementation dianggap memenuhi scope yang telah disepakati jika:

- [ ] Repository `billing-service` menggunakan port `8084` dan application name `billing-service`.
- [ ] Service menggunakan Java 25, Spring Boot 4.1.1, Maven, YAML, virtual threads, dan Spring Cloud Config Client.
- [ ] Service menggunakan PostgreSQL database tunggal `cazka` dan hanya memiliki logical ownership atas `tariff_configs`.
- [ ] Manual SQL migration tersedia dan melalui pre-check/post-check; tidak ada Flyway/Liquibase/auto-migration.
- [ ] API-BIL-01, API-BIL-02, API-BIL-03 mengikuti route/method/access dan envelope yang telah direkonsiliasi.
- [ ] Owner dapat membuat tarif, Operator hanya dapat membaca.
- [ ] Tarif global menyimpan seluruh komponen tarif baru dalam integer Rupiah.
- [ ] Tarif history tetap tersedia dan nilai ekonomi tariff snapshot tidak berubah setelah digunakan sesi.
- [ ] Effective date mengikuti midnight Asia/Jakarta; field API dan activation mechanism telah disetujui sebelum dinyatakan production-ready.
- [ ] Kalkulasi rental, energy, dan total sesuai formula resmi.
- [ ] Energy delta dan biaya tidak dihitung jika snapshot meter invalid/hilang/reset/final<initial.
- [ ] Billing Service tidak memotong saldo, menulis wallet ledger, mengubah session status, atau mengakses tabel service lain.
- [ ] Internal calculation invocation contract sudah disetujui sebelum digunakan lintas-service.
- [ ] DTO memakai Java class biasa, bukan record; JPA Entity tidak terekspos pada API.
- [ ] Logging menggunakan Logback + SLF4J structured JSON; Request ID/trace context diteruskan; secret tidak muncul dalam log.
- [ ] Unit, integration, API contract, persistence, concurrency, error, dan logging tests yang relevan lulus.
- [ ] Semua keputusan PENDING yang memblokir flow tariff schedule dan cross-service calculation ditutup sebelum implementasi lintas-service dinyatakan selesai.

---

# 22. Risks, Assumptions, dan Constraints

| ID | Risiko/asumsi/constraint | Dampak | Mitigasi/validasi | Status |
|---|---|---|---|---|
| BIL-R-001 | API Schema masih menggunakan field time block/kWh/overtime/max daily. | Implementasi dapat memakai rumus lama yang sudah di-drop. | Revisi API Schema sebelum contract implementation. | PENDING reconciliation |
| BIL-R-002 | API-BIL-03 tidak meminta effective date. | Tidak bisa menjamin tarif berlaku pada tanggal yang diminta Owner. | Tambah tanggal efektif pada contract setelah approval. | PENDING |
| BIL-R-003 | Mekanisme aktivasi tarif masa depan belum didefinisikan. | `is_active` dan effective interval berpotensi tidak konsisten. | Putuskan activation semantics dan transaction flow. | PENDING |
| BIL-R-004 | Internal catalog hanya mendefinisikan INT-BIL-01 get active tariff. | Core tidak memiliki kontrak resmi untuk memanggil billing calculation. | Finalisasi internal calculation contract; jangan akses DB langsung. | PENDING |
| BIL-R-005 | Tarif record yang sudah direferensikan sesi harus immutable, tetapi effective interval lama perlu ditutup ketika tarif baru berlaku. | Update history bisa mengubah nilai yang dianggap snapshot. | Definisikan immutable economic fields vs lifecycle fields (`effective_to`, `is_active`). | PENDING detail teknis |
| BIL-R-006 | PLNCost tersedia pada tariff, tetapi formula rounding `estimated_pln_cost_rp` belum didefinisikan. | Margin analytics dapat berbeda antar service. | Definisikan formula, rounding, dan data writer pada Analytics/Session PRD. | PENDING |
| BIL-R-007 | Billing dan Session berada di satu database fisik tetapi beda ownership. | Developer mungkin melakukan direct cross-service query. | Role/grant dan code review boundary. | Baseline boundary DISETUJUI; role PENDING |
| BIL-R-008 | Tidak ada dedicated Billing enum pada Enum Catalog. | Field status `is_active` bisa salah dimodelkan sebagai enum. | Pertahankan boolean; update Enum Catalog hanya bila memang enum baru ditambahkan. | NOT REQUIRED saat ini |
| BIL-R-009 | Tidak ada idempotency field untuk API-BIL-03 pada contoh API Schema. | Double submit dapat membuat dua tariff record. | Tentukan duplicate-submit handling tanpa menambah contract sepihak. | PENDING |
| BIL-R-010 | Harga/rate tidak ditetapkan dalam PRD. | Contoh harga dapat dianggap sebagai harga resmi. | Jangan hard-code nilai contoh; Owner memasukkan nilai aktual. | DISETUJUI |

## 22.1 Assumptions

- Satu tarif berlaku global untuk seluruh station.
- Dashboard dan API Gateway bertanggung jawab mengirim caller role/identity yang terverifikasi.
- Tarif yang pernah digunakan session dipertahankan untuk audit dan historical calculation.
- Core tetap menjadi orchestrator utama Tap In/Tap Out; Billing tidak menerima MQTT langsung.

## 22.2 Constraints

- Hanya satu PostgreSQL database `cazka`.
- Satu runtime environment `development`.
- Semua secret disuplai melalui Spring Cloud Config Server; service tidak mengambil secret dari AWS Secrets Manager langsung.
- Tidak ada CI/CD atau deployment requirement pada PRD ini.
- Tidak ada direct DB access lintas service.
- Tidak ada payment gateway, top-up, automatic refund, overtime, max daily cap.

---

# 23. Pending Decisions

| ID | Keputusan yang diperlukan | Mengapa | Dampak jika belum diputuskan | Status |
|---|---|---|---|---|
| BIL-P-001 | Apakah API-BIL-03 menerima `effectiveDate` (`YYYY-MM-DD`, Asia/Jakarta) atau ada bentuk field lain? | API source tidak memuat tanggal efektif, sedangkan business rule mewajibkan effective date. | Create tariff contract belum final. | PENDING |
| BIL-P-002 | Bagaimana future tariff diaktifkan tepat pada 00.00 Asia/Jakarta? | Perlu sinkronisasi `is_active`, `effective_from`, `effective_to`. | Tarif masa depan tidak boleh diaktifkan dengan asumsi. | PENDING |
| BIL-P-003 | Apa definisi final `is_active`: current effective tariff, administratively enabled, atau status lain? | ERD punya boolean dan partial unique index satu active. | Query aktif dan future scheduling belum final. | PENDING |
| BIL-P-004 | Apa kontrak internal untuk `CalculateSessionBill` (ID, HTTP path/transport, request/response, error)? | Hanya INT-BIL-01 yang tercantum saat ini. | Core tidak boleh membuat direct DB access atau duplicate formula. | PENDING |
| BIL-P-005 | Bagaimana `estimated_pln_cost_rp` dihitung, dibulatkan, dan service mana yang menulisnya? | General PRD menyebut analytics; ERD mencatat kolom pada charging_sessions; rounding belum ditentukan. | Margin analytics belum dapat dianggap final. | PENDING |
| BIL-P-006 | Apakah API-BIL-03 membutuhkan idempotency key dan apa duplicate request behavior? | Create tariff merupakan mutation; kontrak saat ini tidak mencantumkan key. | Retry/double submit semantics belum final. | PENDING |
| BIL-P-007 | Apa urutan default history dan pagination response metadata? | API contoh hanya memuat query page/limit dan data array. | Contract query/result ordering perlu ditutup. | PENDING |
| BIL-P-008 | Kode dan HTTP status untuk internal invalid meter/tariff snapshot error? | Tidak ada di API Schema internal yang tersedia. | Error mapping antar-service belum final. | PENDING |
| BIL-P-009 | Database role name dan GRANT final untuk Billing. | Satu database dipakai bersama dengan logical ownership. | Least-privilege DB access belum lengkap. | PENDING pada General PRD |

---

# 24. Reconciliation dan Change Impact

## 24.1 API Schema

| Endpoint/area | Tindakan |
|---|---|
| `API-BIL-01` | Pertahankan GET `/api/v1/tariffs/active`; ganti field tarif lama dengan `baseFeeRp`, `energyRateRpPerWh`, `rentalRateRpPerMinute`, `minBalanceRequiredRp`, `plnCostRpPerKwh`. |
| `API-BIL-02` | Pertahankan GET `/api/v1/tariffs/history`; ubah field item history ke canonical integer-rupiah fields. |
| `API-BIL-03` | Pertahankan POST `/api/v1/tariffs`; hapus time-block, fee-per-kWh, max-session, overtime, max-daily fields; tambahkan effective date hanya setelah keputusan. |
| `INT-BIL-01` | Lengkapi request/response, transport, security, error, timeout, dan data contract untuk active tariff lookup. |
| Internal calculation | Definisikan contract baru melalui approval terpisah sebelum digunakan oleh Core. Jangan menambahkan ID/path sepihak. |
| API amount representation | Ubah nilai uang dari decimal Rupiah ke integer Rupiah. |

## 24.2 ERD v0.4

- Billing owns only `tariff_configs`.
- Keep base/rental/energy/minimum-balance/PLN values as `BIGINT` Rupiah.
- Keep `effective_from`, `effective_to`, `is_active`, `created_by`, `created_at`.
- No `time_block_minutes`, `fee_per_time_block`, `fee_per_kwh`, `max_session_duration_minutes`, `overtime_fee_per_block`, or `max_daily_fee`.
- `created_by` remains a logical reference to Auth `users.id`, not a physical FK.
- Partial unique index and non-negative/effective-range checks are implemented via manual SQL.

## 24.3 Enum Catalog

Tidak ada enum Billing khusus yang harus ditambahkan berdasarkan ERD v0.4. `is_active` tetap boolean. Jangan menambahkan enum tariff status tanpa kebutuhan dan approval.

## 24.4 MQTT Catalog

Tidak ada perubahan MQTT langsung yang dimiliki Billing. Billing tidak memerlukan MQTT topic, payload, QoS, atau IoT policy.

## 24.5 Consumer Impact

| Consumer | Impact |
|---|---|
| Dashboard | Perlu menggunakan canonical tariff field names dan integer Rupiah setelah API Schema diperbarui. |
| Core Service | Perlu mengambil active tariff melalui INT-BIL-01 dan menunggu kontrak internal calculation. |
| Session Service | Menyimpan `tariff_id` serta menerima breakdown via orchestrator; tidak query `tariff_configs` langsung. |
| Card Service | Menerima total amount dari orchestrator untuk charge; Billing tidak memanggil Card secara langsung kecuali arsitektur disetujui berbeda. |
| Analytics Service | Menggunakan PLN rate/biaya sesi untuk estimasi/gross margin sesuai formula yang akan difinalisasi. |

---

# Lampiran A. Glossary

| Istilah | Definisi |
|---|---|
| Base fee | Biaya dasar yang dikenakan satu kali per sesi dan dibayar saat Tap Out. |
| Energy rate | Tarif Rupiah per Wh. |
| Energy cost | Energy delta sesi dikalikan energy rate; fractional Rupiah dibulatkan ke atas. |
| Rental rate | Tarif Rupiah per menit. |
| Rental cost | Rental minutes (ceil durasi detik/60) dikalikan rental rate. |
| Minimum balance | Batas saldo minimum yang diperiksa saat Tap In oleh flow Card/Core. |
| PLN cost per kWh | Nilai biaya PLN per kWh yang dikonfigurasi Owner untuk kebutuhan estimasi margin. |
| Effective date | Tanggal lokal `Asia/Jakarta` mulai berlakunya tarif pada pukul 00.00. |
| Tariff snapshot | Tariff ID yang diikatkan pada charging session saat Tap In; tidak berubah ketika tarif baru dibuat. |
| Tariff history | Kumpulan tariff records dan effective intervals yang disimpan pada `tariff_configs`. |
| Billing breakdown | Hasil komponen base/rental/energy/total sebelum debit dilakukan oleh Card Service. |
| Logical ownership | Tanggung jawab domain atas tabel meskipun seluruh tabel berada di satu database fisik. |

# Lampiran B. Review Notes

1. PRD ini merupakan individual PRD pertama untuk Billing Service setelah Auth Service, mengikuti urutan repository resmi CAZKA.
2. Route/method/role API-BIL-01 sampai API-BIL-03 diambil dari API Schema yang tersedia.
3. Contoh payload API saat ini masih menggunakan field tarif lama. Bagian canonical field pada PRD ini adalah kebutuhan reconciliation ke ERD v0.4, bukan klaim bahwa API Schema sudah diperbarui.
4. `tariff_configs` adalah satu-satunya tabel yang dimiliki Billing pada ERD v0.4.
5. Formula billing berasal dari General & Engineering PRD v1.1; detail PLN-cost rounding dan internal calculate contract masih PENDING.
6. Dokumen ini tidak memperkenalkan top-up, refund, overtime, max daily fee, database terpisah, atau MQTT client untuk Billing.
7. Dokumen ini tidak mendefinisikan CI/CD maupun deployment.
