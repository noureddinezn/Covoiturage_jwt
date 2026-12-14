package com.api.exception;

import java.time.LocalDateTime;

// Stable response body for authentication (401) and authorization (403) errors.
public record SecurityApiError(
        LocalDateTime timestamp,
        int code,
        String type,
        String message,
        String chemin
) {}
