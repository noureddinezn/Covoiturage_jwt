package com.api.security;

import com.api.entity.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;

@Service
public class JwtService {

    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);
    private final SecretKey signingKey;
    private final JwtParser accessTokenParser;

    public JwtService(@Value("${JWT_SECRET}") String encodedSecret) {
        // The secret comes from configuration as Base64; never put it in source control.
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(encodedSecret));
        accessTokenParser = Jwts.parser().verifyWith(signingKey).build();
    }

    public String generateAccessToken(Utilisateur utilisateur) {
        Long userId = Objects.requireNonNull(utilisateur.getId(), "Identifiant utilisateur requis");
        Instant issuedAt = Instant.now();

        // A short-lived token carries only the user ID and role needed by the API.
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim("role", utilisateur.getRole().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(ACCESS_TOKEN_LIFETIME)))
                .signWith(signingKey)
                .compact();
    }

    public Claims parseAccessToken(String token) {
        // Parsing also checks the signature and expiry; invalid tokens throw a JwtException.
        Claims claims = accessTokenParser.parseSignedClaims(token).getPayload();
        if (claims.getExpiration() == null) {
            throw new MalformedJwtException("Date d'expiration manquante");
        }
        return claims;
    }
}
