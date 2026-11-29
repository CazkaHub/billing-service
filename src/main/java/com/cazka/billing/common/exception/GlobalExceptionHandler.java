package com.cazka.billing.common.exception;

import com.cazka.billing.common.web.ApiErrorResponse;
import com.cazka.billing.common.web.FieldErrorDetail;
import com.cazka.billing.tariff.domain.exception.BillingException;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(BillingException.class)
    public ResponseEntity<ApiErrorResponse> handleBillingException(BillingException ex) {
        return ResponseEntity.status(ex.getHttpStatus())
                .body(ApiErrorResponse.of(ex.getErrorCode(), ex.getMessage(), clock.instant()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex) {
        List<FieldErrorDetail> fieldErrors =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(this::toFieldErrorDetail)
                        .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.invalidTariffValues(fieldErrors, clock.instant()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(
                        ApiErrorResponse.of(
                                "ERR_INVALID_TARIFF_VALUES",
                                "Format request body tidak valid",
                                clock.instant()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(
                        ApiErrorResponse.of(
                                "ERR_FORBIDDEN_ROLE",
                                "Hanya OWNER yang dapat mengubah konfigurasi tarif",
                                clock.instant()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpectedException(Exception ex) {
        log.error("Unhandled internal error in billing-service", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(
                        ApiErrorResponse.of(
                                "ERR_INTERNAL_SERVER_ERROR",
                                "Terjadi kesalahan internal pada server",
                                clock.instant()));
    }

    private FieldErrorDetail toFieldErrorDetail(FieldError fieldError) {
        String message =
                fieldError.getDefaultMessage() != null
                        ? fieldError.getDefaultMessage()
                        : "Nilai tidak valid";
        return new FieldErrorDetail(fieldError.getField(), message);
    }
}
