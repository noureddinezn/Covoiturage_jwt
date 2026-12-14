package com.api.logging;

import com.api.security.CurrentUserId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

public class HttpRequestLoggingFilter extends OncePerRequestFilter {
    public static final String CONFLICT_REASON = HttpRequestLoggingFilter.class.getName() + ".conflictReason";

    private static final Logger log = LoggerFactory.getLogger(HttpRequestLoggingFilter.class);
    private static final Pattern RESOURCE_ROUTE = Pattern.compile(
            "/api/(conducteurs|passagers|vehicules|trajets|reservations|points-arret)"
                    + "(?:/(?:([0-9]+)(?:/(annuler|terminer))?|(recherche)|trajet/([0-9]+)))?");
    private static final Pattern AUTH_ROUTE = Pattern.compile("/api/auth/(login|refresh|logout)");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            // Log static route templates. Never log the raw URL or request data.
            setRouteContext(request);
            Long userId = CurrentUserId.getOrNull();
            MDC.put("user", userId == null ? "anonymous" : userId.toString());
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String role = userId == null ? "anonymous" : authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .findFirst()
                    .orElse("unknown")
                    .replaceFirst("^ROLE_", "");
            MDC.put("role", role);
            chain.doFilter(request, response);
        } finally {
            try {
                logResponse(request, response.getStatus());
            } finally {
                MDC.clear();
            }
        }
    }

    private void logResponse(HttpServletRequest request, int status) {
        MDC.put("httpStatus", Integer.toString(status));
        if (status == 401 || status == 403) {
            log.warn("security_request_denied {}", keyValue("event", "security_denied"));
        } else if (status == 409) {
            Object reason = request.getAttribute(CONFLICT_REASON);
            log.warn("request_conflict {} {}", keyValue("event", "http_conflict"),
                    keyValue("conflictReason", reason == null ? "unspecified_conflict" : reason));
        } else {
            log.info("http_request_completed");
        }
    }

    private void setRouteContext(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String endpoint = "unmapped";
        MDC.put("businessId", "none");
        Matcher resource = RESOURCE_ROUTE.matcher(path);
        if (resource.matches()) {
            String collection = resource.group(1);
            endpoint = "/api/" + collection;
            if (resource.group(2) != null) {
                endpoint += "/{id}";
                if (resource.group(3) != null) {
                    endpoint += "/" + resource.group(3);
                }
            } else if (resource.group(4) != null) {
                endpoint += "/recherche";
            } else if (resource.group(5) != null) {
                endpoint += "/trajet/{trajetId}";
            }
        } else if (AUTH_ROUTE.matcher(path).matches() || "/".equals(path)) {
            endpoint = path;
        }

        MDC.put("endpoint", endpoint);
    }
}
