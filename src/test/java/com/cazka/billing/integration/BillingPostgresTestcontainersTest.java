package com.cazka.billing.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.cazka.billing.support.TestJwtSupport;
import com.cazka.billing.tariff.infrastructure.persistence.entity.TariffJpaEntity;
import com.cazka.billing.tariff.infrastructure.persistence.repository.SpringDataTariffRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class BillingPostgresTestcontainersTest {

    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18-alpine")
                    .withDatabaseName("cazka")
                    .withUsername("cazka_test")
                    .withPassword("cazka_test");

    @Autowired private SpringDataTariffRepository tariffRepository;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add(
                "spring.sql.init.schema-locations",
                () -> "classpath:db/manual/001__create_tariff_configs.sql");
        registry.add("cazka.security.jwt.public-key", TestJwtSupport::publicKeyPem);
    }

    @Test
    void manualSqlMigrationAndHibernateValidateShouldWorkOnPostgres18() {
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();
        tariffRepository.saveAndFlush(
                new TariffJpaEntity(
                        id,
                        "PG18 Tariff",
                        1000L,
                        10L,
                        50L,
                        5000L,
                        1445L,
                        true,
                        now,
                        null,
                        UUID.randomUUID(),
                        now));
        assertThat(tariffRepository.findById(id)).isPresent();
    }
}
