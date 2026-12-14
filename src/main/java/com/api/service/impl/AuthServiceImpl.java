package com.api.service.impl;

import com.api.dto.request.LoginRequest;
import com.api.dto.response.TokenResponse;
import com.api.entity.RefreshToken;
import com.api.entity.Utilisateur;
import com.api.exception.UnauthorizedException;
import com.api.repository.RefreshTokenRepository;
import com.api.repository.UtilisateurRepository;
import com.api.security.JwtService;
import com.api.service.AuthService;
import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);
    private static final String INVALID_REFRESH_TOKEN = "Refresh Token invalide ou expiré.";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthenticationManager authenticationManager;
    private final UtilisateurRepository utilisateurRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;

    public AuthServiceImpl(AuthenticationManager authenticationManager,
                           UtilisateurRepository utilisateurRepository,
                           RefreshTokenRepository refreshTokenRepository,
                           JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.utilisateurRepository = utilisateurRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public TokenResponse login(LoginRequest request) {
        try {
            // Check the email and password, then create both tokens for the matching account.
            authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    request.email(), request.password()));
            Utilisateur utilisateur = utilisateurRepository.findByEmail(request.email())
                    .orElseThrow(() -> new UnauthorizedException("Identifiants invalides."));
            TokenResponse tokens = issueTokens(utilisateur);
            logSecurityEvent("login", utilisateur, "success", HttpStatus.OK.value(), false);
            return tokens;
        } catch (AuthenticationException exception) {
            logSecurityEvent("login", "anonymous", "anonymous", "failure",
                    HttpStatus.UNAUTHORIZED.value(), true);
            throw exception;
        }
    }

    @Override
    @Transactional
    public TokenResponse refresh(String rawToken) {
        try {
            // Find the saved token by its hash so the raw value is never stored in the database.
            RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawToken))
                    .orElseThrow(() -> new UnauthorizedException(INVALID_REFRESH_TOKEN));
            Instant now = Instant.now();
            if (oldToken.getRevokedAt() != null || !oldToken.getExpiresAt().isAfter(now)
                    || !oldToken.getUtilisateur().isEnabled()) {
                throw new UnauthorizedException(INVALID_REFRESH_TOKEN);
            }

            // Rotation: revoke the old token before issuing its replacement.
            oldToken.setRevokedAt(now);
            refreshTokenRepository.save(oldToken);
            TokenResponse tokens = issueTokens(oldToken.getUtilisateur());
            logSecurityEvent("refresh", oldToken.getUtilisateur(), "success", HttpStatus.OK.value(), false);
            return tokens;
        } catch (UnauthorizedException exception) {
            logSecurityEvent("refresh", "anonymous", "anonymous", "failure",
                    HttpStatus.UNAUTHORIZED.value(), true);
            throw exception;
        }
    }

    @Override
    @Transactional
    public void logout(String rawToken) {
        // Logging out revokes a known token; an unknown token does not reveal whether it existed.
        Optional<RefreshToken> tokenResult =
                refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawToken));
        if (tokenResult.isEmpty()) {
            logSecurityEvent("logout", "anonymous", "anonymous", "unknown_token",
                    HttpStatus.NO_CONTENT.value(), true);
            return;
        }

        RefreshToken token = tokenResult.get();
        Utilisateur utilisateur = token.getUtilisateur();
        if (token.getRevokedAt() != null) {
            logSecurityEvent("logout", utilisateur, "already_revoked", HttpStatus.NO_CONTENT.value(), true);
            return;
        }

        token.setRevokedAt(Instant.now());
        refreshTokenRepository.save(token);
        logSecurityEvent("logout", utilisateur, "success", HttpStatus.NO_CONTENT.value(), false);
    }

    private TokenResponse issueTokens(Utilisateur utilisateur) {
        String rawRefreshToken = generateRefreshToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUtilisateur(utilisateur);
        refreshToken.setTokenHash(hashToken(rawRefreshToken));
        refreshToken.setExpiresAt(Instant.now().plus(REFRESH_TOKEN_LIFETIME));
        refreshTokenRepository.save(refreshToken);
        return new TokenResponse(jwtService.generateAccessToken(utilisateur), rawRefreshToken, "Bearer");
    }

    private String generateRefreshToken() {
        // SecureRandom creates a token that is difficult to guess.
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String hashToken(String rawToken) {
        try {
            // SHA-256 lets us look up a token without saving its reusable raw value.
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponible.", exception);
        }
    }

    private void logSecurityEvent(String event, Utilisateur utilisateur, String result, int httpStatus,
                                  boolean warning) {
        logSecurityEvent(event, utilisateur.getId().toString(), utilisateur.getRole().name(), result, httpStatus, warning);
    }

    private void logSecurityEvent(String event, String user, String role, String result, int httpStatus,
                                  boolean warning) {
        // Keep the request fields for the auth-event log, then restore them for the HTTP log.
        String previousUser = MDC.get("user");
        String previousRole = MDC.get("role");
        String previousStatus = MDC.get("httpStatus");
        MDC.put("user", user);
        MDC.put("role", role);
        MDC.put("httpStatus", Integer.toString(httpStatus));
        try {
            if (warning) {
                log.warn("security_event {} {}", StructuredArguments.keyValue("event", event),
                        StructuredArguments.keyValue("result", result));
            } else {
                log.info("security_event {} {}", StructuredArguments.keyValue("event", event),
                        StructuredArguments.keyValue("result", result));
            }
        } finally {
            restoreMdc("user", previousUser);
            restoreMdc("role", previousRole);
            restoreMdc("httpStatus", previousStatus);
        }
    }

    private void restoreMdc(String key, String value) {
        if (value == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, value);
        }
    }
}
