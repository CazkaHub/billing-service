package com.cazka.billing.config;

import com.cazka.billing.common.web.ApiErrorResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, RsaJwtVerifier jwtVerifier, ObjectMapper objectMapper, Clock clock)
            throws Exception {
        JwtAuthenticationFilter jwtFilter =
                new JwtAuthenticationFilter(jwtVerifier, objectMapper, clock);

        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth ->
                        auth.requestMatchers("/actuator/health/**", "/actuator/info")
                                .permitAll()
                                .requestMatchers("/internal/v1/**")
                                .permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/v1/tariffs/active")
                                .hasAnyRole("OWNER", "OPERATOR")
                                .requestMatchers(HttpMethod.GET, "/api/v1/tariffs/history")
                                .hasAnyRole("OWNER", "OPERATOR")
                                .requestMatchers(HttpMethod.POST, "/api/v1/tariffs")
                                .hasRole("OWNER")
                                .anyRequest()
                                .authenticated())
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint(
                                        (request, response, authException) -> {
                                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                                            response.setContentType(
                                                    MediaType.APPLICATION_JSON_VALUE);
                                            response.setCharacterEncoding(
                                                    StandardCharsets.UTF_8.name());
                                            ApiErrorResponse body =
                                                    ApiErrorResponse.of(
                                                            "ERR_UNAUTHORIZED",
                                                            "Token autentikasi tidak valid atau tidak ditemukan",
                                                            clock.instant());
                                            response.getWriter()
                                                    .write(objectMapper.writeValueAsString(body));
                                        })
                                .accessDeniedHandler((request, response, accessDeniedException) -> {
                                    response.setStatus(HttpStatus.FORBIDDEN.value());
                                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                                    ApiErrorResponse body =
                                            ApiErrorResponse.of(
                                                    "ERR_FORBIDDEN_ROLE",
                                                    "Hanya OWNER yang dapat mengubah konfigurasi tarif",
                                                    clock.instant());
                                    response.getWriter()
                                            .write(objectMapper.writeValueAsString(body));
                                }))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
