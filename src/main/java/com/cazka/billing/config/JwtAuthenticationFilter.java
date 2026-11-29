package com.cazka.billing.config;

import com.cazka.billing.common.web.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final RsaJwtVerifier jwtVerifier;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public JwtAuthenticationFilter(
            RsaJwtVerifier jwtVerifier, ObjectMapper objectMapper, Clock clock) {
        this.jwtVerifier = jwtVerifier;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri != null
                && (uri.startsWith("/internal/v1/") || uri.startsWith("/actuator/health"));
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        RsaJwtVerifier.VerificationResult result = jwtVerifier.verify(token);
        if (!result.isValid()) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String message =
                    "ERR_TOKEN_EXPIRED".equals(result.getErrorCode())
                            ? "Access token sudah kedaluwarsa"
                            : "Token autentikasi tidak valid atau tidak ditemukan";
            ApiErrorResponse body =
                    ApiErrorResponse.of(result.getErrorCode(), message, clock.instant());
            response.getWriter().write(objectMapper.writeValueAsString(body));
            return;
        }

        JwtPrincipal principal = result.getPrincipal();
        SimpleGrantedAuthority authority =
                new SimpleGrantedAuthority("ROLE_" + principal.getRole());
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, List.of(authority));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }
}
