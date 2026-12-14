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
import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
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
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.math.BigDecimal;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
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

    private Utilisateur conducteurAUser;
    private Utilisateur conducteurBUser;
    private Utilisateur passagerAUser;
    private Utilisateur passagerBUser;
    private Conducteur conducteurA;
    private Conducteur conducteurB;
    private Passager passagerA;
    private Passager passagerB;
    private Vehicule vehiculeA;
    private Trajet trajetA;
    private Reservation reservationA;
    private PointArret departA;
    private PointArret arriveeA;

    @BeforeEach
    void setUpSecurityFixtures() {
        conducteurAUser = saveUserWithPassword("conducteur.a@example.com", "DriverA123!", Role.CONDUCTEUR);
        conducteurBUser = saveUserWithPassword("conducteur.b@example.com", "DriverB123!", Role.CONDUCTEUR);
        passagerAUser = saveUserWithPassword("passager.a@example.com", "PassengerA123!", Role.PASSAGER);
        passagerBUser = saveUserWithPassword("passager.b@example.com", "PassengerB123!", Role.PASSAGER);

        conducteurA = saveConducteur(conducteurAUser, "conducteur-a");
        conducteurB = saveConducteur(conducteurBUser, "conducteur-b");
        passagerA = savePassager(passagerAUser, "passager-a");
        passagerB = savePassager(passagerBUser, "passager-b");

        vehiculeA = vehiculeRepository.saveAndFlush(Vehicule.builder()
                .marque("Dacia")
                .modele("Logan")
                .immatriculation("TEST-A-123")
                .couleur("Blanc")
                .capacite(4)
                .conducteur(conducteurA)
                .build());

        trajetA = Trajet.builder()
                .conducteur(conducteurA)
                .vehicule(vehiculeA)
                .villeDepart("Rabat")
                .villeArrivee("Casablanca")
                .dateDepart(LocalDateTime.now().plusDays(3))
                .placesProposees(4)
                .statut(StatutTrajet.PUBLIE)
                .build();
        departA = PointArret.builder()
                .ville("Rabat")
                .ordre(0)
                .heurePassage(trajetA.getDateDepart())
                .prixDepuisDepart(BigDecimal.ZERO)
                .build();
        arriveeA = PointArret.builder()
                .ville("Casablanca")
                .ordre(1)
                .heurePassage(trajetA.getDateDepart().plusHours(2))
                .prixDepuisDepart(new BigDecimal("80.00"))
                .build();
        trajetA.addPointArret(departA);
        trajetA.addPointArret(arriveeA);
        trajetA = trajetRepository.saveAndFlush(trajetA);

        reservationA = reservationRepository.saveAndFlush(Reservation.builder()
                .passager(passagerA)
                .trajet(trajetA)
                .pointMontee(departA)
                .pointDescente(arriveeA)
                .nombrePlaces(1)
                .montantTotal(new BigDecimal("80.00"))
                .dateReservation(LocalDateTime.now())
                .statut(StatutReservation.CONFIRMEE)
                .build());
    }

    @Test
    void loginReturnsAccessAndRefreshTokensForValidCredentials() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"passager.a@example.com","password":"PassengerA123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void loginRejectsIncorrectPassword() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"passager.a@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/login"));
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
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/refresh"));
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
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/refresh"));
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
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/refresh"));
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
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/refresh"));
    }

    @Test
    void protectedTripsEndpointAcceptsValidAccessToken() throws Exception {
        mvc.perform(get("/api/trajets")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(passagerAUser))))
                .andExpect(status().isOk());
    }

    @Test
    void protectedTripsEndpointRejectsMissingAccessToken() throws Exception {
        mvc.perform(get("/api/trajets"))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/trajets"));
    }

    @Test
    void protectedTripsEndpointRejectsExpiredAccessToken() throws Exception {
        Instant now = Instant.now();
        String expiredToken = Jwts.builder()
                .subject(passagerAUser.getId().toString())
                .claim("role", Role.PASSAGER.name())
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(SIGNING_KEY)
                .compact();

        mvc.perform(get("/api/trajets")
                        .header(HttpHeaders.AUTHORIZATION, bearer(expiredToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/trajets"));
    }

    @Test
    void validRefreshTokenRotatesAndRevokesTheOldToken() throws Exception {
        MvcResult loginResult = login("passager.a@example.com", "PassengerA123!");
        JsonNode loginBody = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String oldAccessToken = loginBody.get("accessToken").asText();
        String oldRefreshToken = loginBody.get("refreshToken").asText();

        MvcResult refreshResult = mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", oldRefreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        String newAccessToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("accessToken").asText();
        String newRefreshToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("refreshToken").asText();
        assertNotEquals(oldRefreshToken, newRefreshToken);
        assertNotEquals(oldAccessToken, newAccessToken);

        String oldHash = hashToken(oldRefreshToken);
        RefreshToken oldToken = refreshTokenRepository.findAll().stream()
                .filter(token -> token.getTokenHash().equals(oldHash))
                .findFirst().orElseThrow();
        assertNotNull(oldToken.getRevokedAt());
    }

    @Test
    void revokedRefreshTokenIsRejectedWithStandardUnauthorizedBody() throws Exception {
        String oldRefreshToken = loginAndReadRefreshToken(
                "passager.a@example.com", "PassengerA123!");
        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", oldRefreshToken))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("refreshToken", oldRefreshToken))))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/refresh"));
    }

    @Test
    void passengerCannotPublishTripAndGetsStandardForbiddenBody() throws Exception {
        String request = objectMapper.writeValueAsString(java.util.Map.of(
                "conducteurId", conducteurA.getId(),
                "vehiculeId", vehiculeA.getId(),
                "villeDepart", "Rabat",
                "villeArrivee", "Fes",
                "dateDepart", LocalDateTime.now().plusDays(5).toString(),
                "placesProposees", 2
        ));

        mvc.perform(post("/api/trajets")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(passagerAUser)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", "/api/trajets"));
    }

    @Test
    void driverCannotBookASeatAndGetsStandardForbiddenBody() throws Exception {
        String request = objectMapper.writeValueAsString(java.util.Map.of(
                "passagerId", passagerA.getId(),
                "trajetId", trajetA.getId(),
                "pointMonteeId", departA.getId(),
                "pointDescenteId", arriveeA.getId(),
                "nombrePlaces", 1
        ));

        mvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(conducteurAUser)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", "/api/reservations"));
    }

    @Test
    void passengerCannotReadAnotherPassengersReservation() throws Exception {
        mvc.perform(get("/api/reservations/" + reservationA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(passagerBUser))))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN",
                        "/api/reservations/" + reservationA.getId()));
    }

    @Test
    void driverCannotUpdateAnotherDriversVehicle() throws Exception {
        String request = objectMapper.writeValueAsString(java.util.Map.of(
                "marque", "Dacia",
                "modele", "Logan",
                "immatriculation", "UPDATED-A-123",
                "couleur", "Noir",
                "capacite", 4,
                "conducteurId", conducteurA.getId()
        ));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put(VEHICLES + "/" + vehiculeA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(conducteurBUser)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN",
                        VEHICLES + "/" + vehiculeA.getId()));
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
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", "/api/auth/refresh"));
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
        mvc.perform(get(VEHICLES))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", VEHICLES));
    }

    @Test
    void rejectsMissingToken() throws Exception {
        mvc.perform(get(VEHICLES))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", VEHICLES));
    }

    @Test
    void rejectsInvalidToken() throws Exception {
        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer("invalid-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", VEHICLES));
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
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", VEHICLES));
    }

    @Test
    void rejectsTokenWhenAccountWasDisabledAfterIssuance() throws Exception {
        Utilisateur utilisateur = saveUser(Role.CONDUCTEUR);
        String token = jwtService.generateAccessToken(utilisateur);
        utilisateur.setEnabled(false);
        utilisateurRepository.saveAndFlush(utilisateur);

        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", VEHICLES));
    }

    @Test
    void deniesAccessWhenCurrentRoleDoesNotAllowIt() throws Exception {
        Utilisateur utilisateur = saveUser(Role.CONDUCTEUR);
        String token = jwtService.generateAccessToken(utilisateur);
        utilisateur.setRole(Role.PASSAGER);
        utilisateurRepository.saveAndFlush(utilisateur);

        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", VEHICLES));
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
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN",
                        VEHICLES + "/" + vehicule.getId()));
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
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", "/api/trajets"));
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
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", "/api/reservations"));
    }

    @Test
    void passengerCannotReadReservationInSeparateLegacyFixture() throws Exception {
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
        Long reservationId = reservation.getId();

        mvc.perform(get("/api/reservations/" + reservationId)
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtService.generateAccessToken(otherUser))))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN",
                        "/api/reservations/" + reservationId));
    }

    @Test
    void rejectsEmptyBearerWithStandardUnauthorizedBody() throws Exception {
        mvc.perform(get(VEHICLES).header(HttpHeaders.AUTHORIZATION, "Bearer "))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertSecurityError(result, 401, "UNAUTHORIZED", VEHICLES));
    }

    @Test
    void driverCannotReadUpdateOrDeleteAnotherDriversStop() throws Exception {
        String path = "/api/points-arret/" + departA.getId();
        String token = bearer(jwtService.generateAccessToken(conducteurBUser));
        for (var request : java.util.List.of(get(path), put(path)
                .contentType(MediaType.APPLICATION_JSON).content(stopBody(trajetA.getId())), delete(path))) {
            mvc.perform(request.header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden())
                    .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", path));
        }
    }

    @Test
    void driverCannotMoveOwnStopIntoAnotherDriversTrip() throws Exception {
        Trajet trajetB = trajetRepository.saveAndFlush(Trajet.builder()
                .conducteur(conducteurB).vehicule(vehiculeA).villeDepart("Fes").villeArrivee("Meknes")
                .dateDepart(LocalDateTime.now().plusDays(3)).placesProposees(3)
                .statut(StatutTrajet.PUBLIE).build());
        String path = "/api/points-arret/" + departA.getId();
        mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, bearer(jwtService.generateAccessToken(conducteurAUser)))
                        .contentType(MediaType.APPLICATION_JSON).content(stopBody(trajetB.getId())))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", path));
    }

    @Test
    void driverCannotReadListOrSearchAnotherDriversTrip() throws Exception {
        String token = bearer(jwtService.generateAccessToken(conducteurBUser));
        String otherTripPath = "/api/trajets/" + trajetA.getId();
        mvc.perform(get(otherTripPath).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", otherTripPath));
        mvc.perform(get("/api/trajets").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/trajets/recherche").param("villeDepart", "Rabat").param("villeArrivee", "Casablanca")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/trajets/recherche").param("villeDepart", "Rabat").param("villeArrivee", "Casablanca")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jwtService.generateAccessToken(conducteurAUser))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(trajetA.getId()));
    }

    @Test
    void profileDirectorySearchDoesNotExposeContactOrLicenseData() throws Exception {
        String token = bearer(jwtService.generateAccessToken(passagerAUser));
        mvc.perform(get("/api/conducteurs").param("q", "CONDUCTEUR").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").exists()).andExpect(jsonPath("$[0].nom").exists())
                .andExpect(jsonPath("$[0].email").doesNotExist())
                .andExpect(jsonPath("$[0].telephone").doesNotExist())
                .andExpect(jsonPath("$[0].numeroPermis").doesNotExist());
        mvc.perform(get("/api/passagers").param("q", "no such passenger").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void passengerCannotUpdateOrDeleteEvenTheirOwnReservation() throws Exception {
        String token = bearer(jwtService.generateAccessToken(passagerAUser));
        String path = "/api/reservations/" + reservationA.getId();
        for (var request : java.util.List.of(put(path), delete(path))) {
            mvc.perform(request.header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden())
                    .andExpect(result -> assertSecurityError(result, 403, "FORBIDDEN", path));
        }
    }

    @Test
    void duplicateReservationReturnsConflict() throws Exception {
        String body = """
                {"passagerId":%d,"trajetId":%d,"pointMonteeId":%d,"pointDescenteId":%d,"nombrePlaces":1}
                """.formatted(passagerA.getId(), trajetA.getId(), departA.getId(), arriveeA.getId());
        mvc.perform(post("/api/reservations").header(HttpHeaders.AUTHORIZATION, bearer(jwtService.generateAccessToken(passagerAUser)))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    private String stopBody(Long trajetId) {
        return """
                {"trajetId":%d,"ville":"Rabat","ordre":1,"heurePassage":"2030-01-01T10:00:00","prixDepuisDepart":0}
                """.formatted(trajetId);
    }

    private Utilisateur saveUser(Role role) {
        return saveUser("jwt-test@example.com", role);
    }

    private Utilisateur saveUser(String email, Role role) {
        return utilisateurRepository.saveAndFlush(new Utilisateur(email, "unused", role));
    }

    private Conducteur saveConducteur(Utilisateur utilisateur, String prefix) {
        String telephone = String.format("060000%04d", conducteurRepository.count() + 1);
        Conducteur conducteur = Conducteur.builder()
                .nom("Conducteur")
                .prenom(prefix)
                .email(prefix + "@example.com")
                .telephone(telephone)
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

    private Utilisateur saveUserWithPassword(String email, String password) {
        return saveUserWithPassword(email, password, Role.PASSAGER);
    }

    private Utilisateur saveUserWithPassword(String email, String password, Role role) {
        return utilisateurRepository.saveAndFlush(
                new Utilisateur(email, passwordEncoder.encode(password), role));
    }

    private MvcResult login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
    }

    private String loginAndReadRefreshToken() throws Exception {
        return loginAndReadRefreshToken("login-test@example.com", "correct-password");
    }

    private String loginAndReadRefreshToken(String email, String password) throws Exception {
        MvcResult result = login(email, password);
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("refreshToken").asText();
    }

    private void assertSecurityError(MvcResult result, int code, String type, String chemin) throws Exception {
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        Set<String> fields = new HashSet<>();
        Iterator<String> names = body.fieldNames();
        names.forEachRemaining(fields::add);

        assertEquals(Set.of("timestamp", "code", "type", "message", "chemin"), fields);
        assertTrue(body.get("timestamp").isTextual() && !body.get("timestamp").asText().isBlank());
        assertEquals(code, body.get("code").asInt());
        assertEquals(type, body.get("type").asText());
        assertTrue(body.get("message").isTextual() && !body.get("message").asText().isBlank());
        assertEquals(chemin, body.get("chemin").asText());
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
