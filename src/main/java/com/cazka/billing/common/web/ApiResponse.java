package com.cazka.billing.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private final boolean success;
    private final String code;
    private final String message;
    private final T data;
    private final PageMeta meta;
    private final Instant timestamp;

    public ApiResponse(
            boolean success,
            String code,
            String message,
            T data,
            PageMeta meta,
            Instant timestamp) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
        this.meta = meta;
        this.timestamp = timestamp;
    }

    public static <T> ApiResponse<T> ok(String code, String message, T data, Instant timestamp) {
        return new ApiResponse<>(true, code, message, data, null, timestamp);
    }

    public static <T> ApiResponse<T> okPaged(
            String code, String message, T data, PageMeta meta, Instant timestamp) {
        return new ApiResponse<>(true, code, message, data, meta, timestamp);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    public PageMeta getMeta() {
        return meta;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
