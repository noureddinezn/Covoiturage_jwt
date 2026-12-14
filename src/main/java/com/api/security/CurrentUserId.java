package com.api.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUserId {

    private CurrentUserId() {}

    public static Long getOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // The JWT filter stores the database ID as the authenticated principal.
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            return null;
        }
        return userId;
    }
}
