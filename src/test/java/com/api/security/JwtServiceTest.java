package com.api.security;

import com.api.entity.Utilisateur;
import com.api.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private final SecretKey signingKey = Jwts.SIG.HS256.key().build();
    private final JwtService jwtService = new JwtService(Encoders.BASE64.encode(signingKey.getEncoded()));

    @Test
    void readsSubjectAndRoleFromValidAccessToken() {
        Claims claims = jwtService.parseAccessToken(generateAccessToken());

        assertEquals("42", claims.getSubject());
        assertEquals("PASSAGER", claims.get("role", String.class));
    }

    @Test
    void rejectsExpiredAccessToken() {
        String token = Jwts.builder()
                .subject("42")
                .claim("role", "PASSAGER")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(signingKey)
                .compact();

        assertThrows(ExpiredJwtException.class, () -> jwtService.parseAccessToken(token));
    }

    @Test
    void rejectsAccessTokenWithModifiedPayload() {
        String[] parts = generateAccessToken().split("\\.");
        String modifiedPayload = Encoders.BASE64URL.encode(
                "{\"sub\":\"42\",\"role\":\"CONDUCTEUR\"}".getBytes(StandardCharsets.UTF_8));
        String modifiedToken = String.join(".", parts[0], modifiedPayload, parts[2]);

        assertThrows(SignatureException.class, () -> jwtService.parseAccessToken(modifiedToken));
    }

    @Test
    void rejectsSignedTokenWithoutExpiration() {
        String token = Jwts.builder()
                .subject("42")
                .claim("role", "PASSAGER")
                .signWith(signingKey)
                .compact();

        assertThrows(MalformedJwtException.class, () -> jwtService.parseAccessToken(token));
    }

    private String generateAccessToken() {
        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setId(42L);
        utilisateur.setRole(Role.PASSAGER);
        return jwtService.generateAccessToken(utilisateur);
    }
}
