package com.api.exception;

import java.time.LocalDateTime;

public record SecurityApiError(
        LocalDateTime timestamp,
        int code,
        String type,
        String message,
        String chemin
) {}
