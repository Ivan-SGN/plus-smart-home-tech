package ru.yandex.practicum.product.exception;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(

        int status,

        String message,

        Instant timestamp,

        Map<String, String> validationErrors
) {
    public ErrorResponse(int status, String message) {
        this(status, message, Instant.now(), null);
    }

    public ErrorResponse(int status, String message, Map<String, String> validationErrors) {
        this(status, message, Instant.now(), validationErrors);
    }
}