package com.api.security;

import com.api.entity.Utilisateur;
import com.api.entity.RefreshToken;
import com.api.entity.Conducteur;
import com.api.entity.Passager;
import com.api.entity.PointArret;
import com.api.entity.Reservation;
import com.api.entity.Trajet;
import com.api.entity.Vehicule;
import com.api.enums.Role;
import com.api.enums.StatutReservation;
import com.api.enums.StatutTrajet;
import com.api.repository.ConducteurRepository;
import com.api.repository.PassagerRepository;
import com.api.repository.ReservationRepository;
import com.api.repository.RefreshTokenRepository;
import com.api.repository.TrajetRepository;
import com.api.repository.UtilisateurRepository;
import com.api.repository.VehiculeRepository;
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
import java.math.BigDecimal;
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
    private ConducteurRepository conducteurRepository;

    @Autowired
    private PassagerRepository passagerRepository;

    @Autowired
    private TrajetRepository trajetRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private VehiculeRepository vehiculeRepository;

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

    @Test
    void deniesVehicleAccessWhenItBelongsToAnotherDriver() throws Exception {
        Utilisateur ownerUser = saveUser("owner@example.com", Role.CONDUCTEUR);
        Utilisateur otherUser = saveUser("other@example.com", Role.CONDUCTEUR);
        Conducteur owner = saveConducteur(ownerUser, "owner");
        Vehicule vehicule = vehiculeRepository.saveAndFlush(Vehicule.builder()
                .marque("Dacia")
                .modele("Logan")
                .immatriculation("12345-A-6")
                .couleur("Blanc")
                .capacite(4)
                .conducteur(owner)
                .build());

        mvc.perform(get(VEHICLES + "/" + vehicule.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(otherUser))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void allowsDriverToReadTheirOwnVehicle() throws Exception {
        Utilisateur ownerUser = saveUser("owner@example.com", Role.CONDUCTEUR);
        Conducteur owner = saveConducteur(ownerUser, "owner");
        Vehicule vehicule = vehiculeRepository.saveAndFlush(Vehicule.builder()
                .marque("Dacia")
                .modele("Logan")
                .immatriculation("12345-A-6")
                .couleur("Blanc")
                .capacite(4)
                .conducteur(owner)
                .build());

        mvc.perform(get(VEHICLES + "/" + vehicule.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(ownerUser))))
                .andExpect(status().isOk());
    }

    @Test
    void passengerCannotPublishATrip() throws Exception {
        Utilisateur passenger = saveUser(Role.PASSAGER);

        mvc.perform(post("/api/trajets")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jwtService.generateAccessToken(passenger)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"conducteurId":1,"vehiculeId":1,"villeDepart":"Rabat",
                                 "villeArrivee":"Casa","dateDepart":"2030-01-01T10:00:00",
                                 "placesProposees":2}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void driverCannotCreateAReservation() throws Exception {
        Utilisateur driver = saveUser(Role.CONDUCTEUR);

        mvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jwtService.generateAccessToken(driver)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"passagerId":1,"trajetId":1,"pointMonteeId":1,
                                 "pointDescenteId":2,"nombrePlaces":1}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void passengerCannotReadAnotherPassengersReservation() throws Exception {
        Utilisateur ownerUser = saveUser("owner@example.com", Role.PASSAGER);
        Utilisateur otherUser = saveUser("other@example.com", Role.PASSAGER);
        Passager owner = savePassager(ownerUser, "owner");
        Conducteur driver = saveConducteur(saveUser("driver@example.com", Role.CONDUCTEUR), "driver");
        Vehicule vehicule = vehiculeRepository.saveAndFlush(Vehicule.builder()
                .marque("Dacia")
                .modele("Logan")
                .immatriculation("12345-A-6")
                .couleur("Blanc")
                .capacite(4)
                .conducteur(driver)
                .build());
        Trajet trajet = Trajet.builder()
                .conducteur(driver)
                .vehicule(vehicule)
                .villeDepart("Rabat")
                .villeArrivee("Casa")
                .dateDepart(Instant.now().plusSeconds(86_400).atZone(java.time.ZoneOffset.UTC).toLocalDateTime())
                .placesProposees(2)
                .statut(StatutTrajet.PUBLIE)
                .build();
        PointArret depart = PointArret.builder()
                .ville("Rabat")
                .ordre(0)
                .heurePassage(trajet.getDateDepart())
                .prixDepuisDepart(BigDecimal.ZERO)
                .build();
        PointArret arrivee = PointArret.builder()
                .ville("Casa")
                .ordre(1)
                .heurePassage(trajet.getDateDepart().plusHours(2))
                .prixDepuisDepart(new BigDecimal("50.00"))
                .build();
        trajet.addPointArret(depart);
        trajet.addPointArret(arrivee);
        trajet = trajetRepository.saveAndFlush(trajet);
        Reservation reservation = Reservation.builder()
                .passager(owner)
                .trajet(trajet)
                .pointMontee(depart)
                .pointDescente(arrivee)
                .nombrePlaces(1)
                .montantTotal(new BigDecimal("50.00"))
                .dateReservation(java.time.LocalDateTime.now())
                .statut(StatutReservation.CONFIRMEE)
                .build();
        reservation = reservationRepository.saveAndFlush(reservation);

        mvc.perform(get("/api/reservations/" + reservation.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(otherUser))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private Utilisateur saveUser(Role role) {
        return saveUser("jwt-test@example.com", role);
    }

    private Utilisateur saveUser(String email, Role role) {
        return utilisateurRepository.saveAndFlush(new Utilisateur(email, "unused", role));
    }

    private Conducteur saveConducteur(Utilisateur utilisateur, String prefix) {
        Conducteur conducteur = Conducteur.builder()
                .nom("Conducteur")
                .prenom(prefix)
                .email(prefix + "@example.com")
                .telephone("0600000001")
                .numeroPermis("PERMIS-" + prefix)
                .utilisateur(utilisateur)
                .build();
        return conducteurRepository.saveAndFlush(conducteur);
    }

    private Passager savePassager(Utilisateur utilisateur, String prefix) {
        Passager passager = Passager.builder()
                .nom("Passager")
                .prenom(prefix)
                .email(prefix + "@example.com")
                .telephone("0600000002")
                .utilisateur(utilisateur)
                .build();
        return passagerRepository.saveAndFlush(passager);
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
