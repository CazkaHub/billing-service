package com.cazka.billing.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cazka.billing.support.TestJwtSupport;
import com.cazka.billing.tariff.infrastructure.persistence.repository.SpringDataTariffRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class BillingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SpringDataTariffRepository tariffRepository;

    private String ownerToken;
    private String operatorToken;

    @DynamicPropertySource
    static void registerJwtPublicKey(DynamicPropertyRegistry registry) {
        registry.add("cazka.security.jwt.public-key", TestJwtSupport::publicKeyPem);
    }

    @BeforeEach
    void setUp() {
        tariffRepository.deleteAll();
        ownerToken = TestJwtSupport.createToken(UUID.randomUUID(), "owner_admin", "OWNER", 900L);
        operatorToken =
                TestJwtSupport.createToken(UUID.randomUUID(), "operator_1", "OPERATOR", 900L);
    }

    @Test
    void fullTariffLifecycleSnapshotImmutabilityAndInternalCalculation() throws Exception {
        String requestId = "req-bil-e2e-001";

        // 1. No active tariff yet -> 404 ERR_ACTIVE_TARIFF_NOT_FOUND
        mockMvc.perform(
                        get("/api/v1/tariffs/active")
                                .header("X-Request-Id", requestId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + operatorToken))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.code").value("ERR_ACTIVE_TARIFF_NOT_FOUND"));

        // 2. OPERATOR cannot create tariff -> 403 ERR_FORBIDDEN_ROLE
        mockMvc.perform(
                        post("/api/v1/tariffs")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + operatorToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "name": "Tarif V1",
                                          "baseFeeRp": 1000,
                                          "energyRateRpPerWh": 10,
                                          "rentalRateRpPerMinute": 50,
                                          "minBalanceRequiredRp": 5000,
                                          "plnCostRpPerKwh": 1445
                                        }
                                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN_ROLE"));

        // 3. OWNER creates Tariff V1 -> 201 TARIFF_CREATED
        MvcResult v1Create =
                mockMvc.perform(
                                post("/api/v1/tariffs")
                                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "name": "Tarif V1",
                                                  "baseFeeRp": 1000,
                                                  "energyRateRpPerWh": 10,
                                                  "rentalRateRpPerMinute": 50,
                                                  "minBalanceRequiredRp": 5000,
                                                  "plnCostRpPerKwh": 1445
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.code").value("TARIFF_CREATED"))
                        .andExpect(jsonPath("$.data.name").value("Tarif V1"))
                        .andExpect(jsonPath("$.data.isActive").value(true))
                        .andReturn();

        JsonNode v1Json = objectMapper.readTree(v1Create.getResponse().getContentAsString());
        String v1TariffId = v1Json.path("data").path("id").asString();
        assertThat(v1TariffId).isNotBlank();

        // 4. OPERATOR reads active tariff (API-BIL-01)
        mockMvc.perform(
                        get("/api/v1/tariffs/active")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.id").value(v1TariffId))
                .andExpect(jsonPath("$.data.baseFeeRp").value(1000))
                .andExpect(jsonPath("$.data.energyRateRpPerWh").value(10))
                .andExpect(jsonPath("$.data.rentalRateRpPerMinute").value(50));

        // 5. OWNER creates Tariff V2 -> scheduled as INCOMING (mandatory 00:00 WIB next day)
        mockMvc.perform(
                        post("/api/v1/tariffs")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "name": "Tarif V2",
                                          "baseFeeRp": 2000,
                                          "energyRateRpPerWh": 20,
                                          "rentalRateRpPerMinute": 100,
                                          "minBalanceRequiredRp": 10000,
                                          "plnCostRpPerKwh": 1500
                                        }
                                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Tarif V2"))
                .andExpect(jsonPath("$.data.isActive").value(false))
                .andExpect(jsonPath("$.data.status").value("INCOMING"));

        // Attempting to schedule a tariff change for today (same day) is rejected -> 400
        String todayWib =
                java.time.LocalDate.now(java.time.ZoneId.of("Asia/Jakarta")).toString();
        mockMvc.perform(
                        post("/api/v1/tariffs")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "name": "Tarif Same Day",
                                          "baseFeeRp": 2500,
                                          "energyRateRpPerWh": 20,
                                          "rentalRateRpPerMinute": 100,
                                          "minBalanceRequiredRp": 10000,
                                          "plnCostRpPerKwh": 1500,
                                          "effectiveDate": "%s"
                                        }
                                        """
                                                .formatted(todayWib)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_INVALID_TARIFF_VALUES"));

        // History returns V1 (ACTIVE) at #1 and V2 (INCOMING) at #2
        mockMvc.perform(
                        get("/api/v1/tariffs/history?page=1&limit=10")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("Tarif V1"))
                .andExpect(jsonPath("$.data[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.data[1].name").value("Tarif V2"))
                .andExpect(jsonPath("$.data[1].status").value("INCOMING"));

        // 6. INT-BIL-01 STILL returns V1 today until 00:00 WIB tomorrow
        mockMvc.perform(get("/internal/v1/tariffs/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tarif V1"))
                .andExpect(jsonPath("$.baseFeeRp").value(1000));

        // 7. INT-BIL-02 calculation using V1 snapshot STILL uses V1 rates (snapshot immutability)
        UUID sessionId = UUID.randomUUID();
        mockMvc.perform(
                        post("/internal/v1/billing/calculate")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "sessionId": "%s",
                                          "tariffId": "%s",
                                          "sessionStatus": "ACTIVE",
                                          "rentalStartedAt": "2026-11-29T10:00:00Z",
                                          "endTime": "2026-11-29T10:02:01Z",
                                          "initialMeterWh": 100.00,
                                          "finalMeterWh": 115.50,
                                          "meterValid": true
                                        }
                                        """
                                                .formatted(sessionId, v1TariffId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalMinutes").value(3))
                .andExpect(jsonPath("$.baseCostRp").value(1000))
                .andExpect(jsonPath("$.rentalCostRp").value(150))
                .andExpect(jsonPath("$.energyCostRp").value(155))
                .andExpect(jsonPath("$.totalCostRp").value(1305));

        // 8. INT-BIL-02 with invalid meter -> 422 ERR_INVALID_ENERGY_READING
        mockMvc.perform(
                        post("/internal/v1/billing/calculate")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "sessionId": "%s",
                                          "tariffId": "%s",
                                          "sessionStatus": "ACTIVE",
                                          "rentalStartedAt": "2026-11-29T10:00:00Z",
                                          "endTime": "2026-11-29T10:02:00Z",
                                          "initialMeterWh": 100.00,
                                          "finalMeterWh": 90.00,
                                          "meterValid": true
                                        }
                                        """
                                                .formatted(sessionId, v1TariffId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_INVALID_ENERGY_READING"));
    }

    @Test
    void createTariffWithNegativeValuesShouldReturn400InvalidTariffValues() throws Exception {
        mockMvc.perform(
                        post("/api/v1/tariffs")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "name": "Bad Tariff",
                                          "baseFeeRp": -100,
                                          "energyRateRpPerWh": 10,
                                          "rentalRateRpPerMinute": 50,
                                          "minBalanceRequiredRp": 5000,
                                          "plnCostRpPerKwh": 1445
                                        }
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_INVALID_TARIFF_VALUES"))
                .andExpect(jsonPath("$.errors").isArray());
    }
}
