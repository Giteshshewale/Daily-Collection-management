package com.dailycollection.common.response;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
    boolean success,
    String requestId,
    Instant timestamp,
    int status,
    String code,
    String message,
    String path,
    List<ValidationError> validationErrors
) {

    public static ApiErrorResponse of(
        String requestId,
        int status,
        String code,
        String message,
        String path,
        List<ValidationError> validationErrors
    ) {
        return new ApiErrorResponse(
            false,
            requestId,
            Instant.now(),
            status,
            code,
            message,
            path,
            validationErrors
        );
    }
}
