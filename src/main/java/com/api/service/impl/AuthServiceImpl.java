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

@Service
public class AuthServiceImpl implements AuthService {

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
        authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                request.email(), request.password()));
        Utilisateur utilisateur = utilisateurRepository.findByEmail(request.email())
                .orElseThrow(() -> new UnauthorizedException("Identifiants invalides."));
        return issueTokens(utilisateur);
    }

    @Override
    @Transactional
    public TokenResponse refresh(String rawToken) {
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException(INVALID_REFRESH_TOKEN));
        Instant now = Instant.now();
        if (oldToken.getRevokedAt() != null || !oldToken.getExpiresAt().isAfter(now)
                || !oldToken.getUtilisateur().isEnabled()) {
            throw new UnauthorizedException(INVALID_REFRESH_TOKEN);
        }

        oldToken.setRevokedAt(now);
        refreshTokenRepository.save(oldToken);
        return issueTokens(oldToken.getUtilisateur());
    }

    @Override
    @Transactional
    public void logout(String rawToken) {
        refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawToken))
                .filter(token -> token.getRevokedAt() == null)
                .ifPresent(token -> {
                    token.setRevokedAt(Instant.now());
                    refreshTokenRepository.save(token);
                });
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
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponible.", exception);
        }
    }
}
