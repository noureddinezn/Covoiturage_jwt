package com.api.security;

import com.api.entity.Utilisateur;
import com.api.entity.RefreshToken;
import com.api.enums.Role;
import com.api.repository.RefreshTokenRepository;
import com.api.repository.UtilisateurRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:jwt-filter",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@Transactional
class JwtAuthenticationIntegrationTest {

    private static final String VEHICLES = "/api/vehicules";
    private static final SecretKey SIGNING_KEY = Jwts.SIG.HS256.key().build();

    @DynamicPropertySource
    static void configureJwtSecret(DynamicPropertyRegistry registry) {
        registry.add("JWT_SECRET", () -> Encoders.BASE64.encode(SIGNING_KEY.getEncoded()));
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void loginReturnsAccessAndRefreshTokensForValidCredentials() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"login-test@example.com","password":"correct-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void loginRejectsIncorrectPassword() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"login-test@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void storesOnlyTheHashedRefreshToken() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");
        String rawRefreshToken = loginAndReadRefreshToken();

        RefreshToken storedToken = refreshTokenRepository.findAll().get(0);

        org.junit.jupiter.api.Assertions.assertNotEquals(rawRefreshToken, storedToken.getTokenHash());
        org.junit.jupiter.api.Assertions.assertEquals(hashToken(rawRefreshToken), storedToken.getTokenHash());
        org.junit.jupiter.api.Assertions.assertTrue(storedToken.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void rejectsUnknownRefreshToken() throws Exception {
        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", "unknown-refresh-token"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/auth/refresh"));
    }

    @Test
    void requiresRefreshTokenInRefreshRequest() throws Exception {
        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void rejectsExpiredRefreshToken() throws Exception {
        Utilisateur utilisateur = saveUser(Role.PASSAGER);
        String expiredRawToken = "expired-refresh-token";
        RefreshToken expiredToken = new RefreshToken();
        expiredToken.setUtilisateur(utilisateur);
        expiredToken.setTokenHash(hashToken(expiredRawToken));
        expiredToken.setExpiresAt(Instant.now().minusSeconds(1));
        refreshTokenRepository.saveAndFlush(expiredToken);

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", expiredRawToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsRefreshTokenWhenAccountIsDisabled() throws Exception {
        Utilisateur utilisateur = saveUser(Role.PASSAGER);
        String rawToken = "disabled-user-refresh-token";
        RefreshToken storedToken = new RefreshToken();
        storedToken.setUtilisateur(utilisateur);
        storedToken.setTokenHash(hashToken(rawToken));
        storedToken.setExpiresAt(Instant.now().plusSeconds(3600));
        refreshTokenRepository.saveAndFlush(storedToken);
        utilisateur.setEnabled(false);
        utilisateurRepository.saveAndFlush(utilisateur);

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", rawToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutOfUnknownRefreshTokenIsIdempotent() throws Exception {
        mvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", "unknown-refresh-token"))))
                .andExpect(status().isNoContent());
    }

    @Test
    void refreshRotatesTokenAndRejectsThePreviousToken() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");
        String oldRefreshToken = loginAndReadRefreshToken();

        MvcResult refreshResult = mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", oldRefreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        String newRefreshToken = com.jayway.jsonpath.JsonPath.read(
                refreshResult.getResponse().getContentAsString(), "$.refreshToken");
        assertNotEquals(oldRefreshToken, newRefreshToken);

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", oldRefreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rotationRevokesTheStoredTokenAndPersistsTheReplacement() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");
        String oldRawToken = loginAndReadRefreshToken();
        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", oldRawToken))))
                .andExpect(status().isOk());

        java.util.List<RefreshToken> storedTokens = refreshTokenRepository.findAll();
        org.junit.jupiter.api.Assertions.assertEquals(2, storedTokens.size());
        org.junit.jupiter.api.Assertions.assertNotNull(storedTokens.get(0).getRevokedAt());
        org.junit.jupiter.api.Assertions.assertNull(storedTokens.get(1).getRevokedAt());
    }

    @Test
    void eachLoginCreatesAnIndependentRefreshToken() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");
        String firstToken = loginAndReadRefreshToken();
        String secondToken = loginAndReadRefreshToken();

        org.junit.jupiter.api.Assertions.assertNotEquals(firstToken, secondToken);
        org.junit.jupiter.api.Assertions.assertEquals(2, refreshTokenRepository.count());
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");
        String refreshToken = loginAndReadRefreshToken();

        mvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", refreshToken))))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutPersistsTheRevocationTimestamp() throws Exception {
        saveUserWithPassword("login-test@example.com", "correct-password");
        String rawToken = loginAndReadRefreshToken();

        mvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", rawToken))))
                .andExpect(status().isNoContent());

        RefreshToken storedToken = refreshTokenRepository.findAll().get(0);
        org.junit.jupiter.api.Assertions.assertNotNull(storedToken.getRevokedAt());
    }

    @Test
    void acceptsValidTokenWithoutCreatingSession() throws Exception {
        String header = bearer(jwtService.generateAccessToken(saveUser(Role.CONDUCTEUR)));

        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, header))
                .andExpect(status().isOk())
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
        mvc.perform(get("/").header(HttpHeaders.AUTHORIZATION, header))
                .andExpect(status().isOk())
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
        mvc.perform(get(VEHICLES)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingToken() throws Exception {
        mvc.perform(get(VEHICLES))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(VEHICLES));
    }

    @Test
    void rejectsInvalidToken() throws Exception {
        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer("invalid-token")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        Utilisateur utilisateur = saveUser(Role.CONDUCTEUR);
        Instant now = Instant.now();
        String token = Jwts.builder()
                .subject(utilisateur.getId().toString())
                .claim("role", utilisateur.getRole().name())
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(SIGNING_KEY)
                .compact();

        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokenWhenAccountWasDisabledAfterIssuance() throws Exception {
        Utilisateur utilisateur = saveUser(Role.CONDUCTEUR);
        String token = jwtService.generateAccessToken(utilisateur);
        utilisateur.setEnabled(false);
        utilisateurRepository.saveAndFlush(utilisateur);

        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deniesAccessWhenCurrentRoleDoesNotAllowIt() throws Exception {
        Utilisateur utilisateur = saveUser(Role.CONDUCTEUR);
        String token = jwtService.generateAccessToken(utilisateur);
        utilisateur.setRole(Role.PASSAGER);
        utilisateurRepository.saveAndFlush(utilisateur);

        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private Utilisateur saveUser(Role role) {
        return utilisateurRepository.saveAndFlush(new Utilisateur("jwt-test@example.com", "unused", role));
    }

    private void saveUserWithPassword(String email, String password) {
        utilisateurRepository.saveAndFlush(new Utilisateur(email, passwordEncoder.encode(password), Role.PASSAGER));
    }

    private String loginAndReadRefreshToken() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"login-test@example.com","password":"correct-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.refreshToken");
    }

    private String hashToken(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
