package com.dailycollection.common.response;

import java.time.Instant;

public record ApiResponse<T>(
    boolean success,
    String requestId,
    Instant timestamp,
    String message,
    T data
) {

    public static <T> ApiResponse<T> success(String requestId, String message, T data) {
        return new ApiResponse<>(true, requestId, Instant.now(), message, data);
    }
}
