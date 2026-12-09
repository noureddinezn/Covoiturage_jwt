package com.api.security;

import com.api.entity.Utilisateur;
import com.api.enums.Role;
import com.api.repository.UtilisateurRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
