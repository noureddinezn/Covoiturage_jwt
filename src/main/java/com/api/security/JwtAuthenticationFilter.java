package com.api.security;

import com.api.entity.Utilisateur;
import com.api.repository.UtilisateurRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private final JwtService jwtService;
    private final UtilisateurRepository utilisateurRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UtilisateurRepository utilisateurRepository) {
        this.jwtService = jwtService;
        this.utilisateurRepository = utilisateurRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);

        // No Bearer token: let Spring Security decide whether this route needs authentication.
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }

        // The JWT subject is the user's database ID.
        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }

        Long userId;

        try {
            String subject = jwtService.parseAccessToken(token).getSubject();
            userId = Long.valueOf(subject);
        } catch (JwtException | IllegalArgumentException exception) {
            // Invalid or expired tokens stay unauthenticated; protected routes will return 401.
            chain.doFilter(request, response);
            return;
        }

        // Check the user again so a disabled account cannot keep using an old token.
        Utilisateur utilisateur = utilisateurRepository.findById(userId).orElse(null);
        if (utilisateur == null || !utilisateur.isEnabled()) {
            chain.doFilter(request, response);
            return;
        }

        // Store the database ID and role for authorization checks later in the request.
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            authenticate(utilisateur);
        }

        chain.doFilter(request, response);
    }

    private void authenticate(Utilisateur utilisateur) {
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + utilisateur.getRole().name());
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                utilisateur.getId(), null, List.of(authority));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
