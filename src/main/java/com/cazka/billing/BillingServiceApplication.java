package com.cazka.billing;

import com.cazka.billing.config.BillingProperties;
import com.cazka.billing.pricing.domain.service.SessionBillCalculator;
import com.cazka.billing.tariff.domain.policy.EffectiveDatePolicy;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableConfigurationProperties(BillingProperties.class)
public class BillingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public EffectiveDatePolicy effectiveDatePolicy(BillingProperties properties) {
        return new EffectiveDatePolicy(ZoneId.of(properties.getBilling().getTimezone()));
    }

    @Bean
    public SessionBillCalculator sessionBillCalculator() {
        return new SessionBillCalculator();
    }
}
