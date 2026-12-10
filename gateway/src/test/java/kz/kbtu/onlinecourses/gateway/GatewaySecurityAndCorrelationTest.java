package kz.kbtu.onlinecourses.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import kz.kbtu.onlinecourses.identity.security.JwtProperties;
import kz.kbtu.onlinecourses.identity.security.JwtService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.io.IOException;
import java.net.InetSocketAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityAndCorrelationTest {

    private static final String TEST_SECRET = "01234567890123456789012345678901";
    private static final String HS384_SECRET = "012345678901234567890123456789012345678901234567";
    private static final String ISSUER = "online-courses-identity";
    private static final MockDownstream MOCK_DOWNSTREAM = MockDownstream.start();

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @DynamicPropertySource
    static void gatewayProperties(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.secret", () -> TEST_SECRET);
        registry.add("app.jwt.issuer", () -> ISSUER);
        registry.add("app.cors.allowed-origin", () -> "http://localhost:3000");
        registry.add("IDENTITY_SERVICE_URL", MOCK_DOWNSTREAM::baseUrl);
        registry.add("ENROLLMENT_SERVICE_URL", MOCK_DOWNSTREAM::baseUrl);
        registry.add("CATALOG_SERVICE_URL", MOCK_DOWNSTREAM::baseUrl);
    }

    @AfterAll
    static void stopMockDownstream() {
        MOCK_DOWNSTREAM.close();
    }

    @Test
    void healthEndpointIsPublic() {
        webTestClient.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void protectedRouteIsRejectedWithoutToken() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void publicRegistrationIsAllowedWithoutToken() {
        webTestClient.post()
                .uri("/api/v1/auth/register")
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .bodyValue("{}")
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void publicLoginIsAllowedWithoutToken() {
        webTestClient.post()
                .uri("/api/v1/auth/login")
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .bodyValue("{}")
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void publicCatalogGetIsAllowedWithoutToken() {
        webTestClient.get()
                .uri("/api/v1/courses")
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void publicCatalogCourseByIdIsAllowedWithoutToken() {
        webTestClient.get()
                .uri("/api/v1/courses/{id}", UUID.randomUUID())
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void publicCatalogLessonsAreAllowedWithoutToken() {
        webTestClient.get()
                .uri("/api/v1/courses/{id}/lessons", UUID.randomUUID())
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void courseMineIsProtected() {
        webTestClient.get()
                .uri("/api/v1/courses/mine")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void validJwtIsAccepted() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), List.of("STUDENT")))
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void identityJwtServiceTokenIsAccepted() {
        User user = new User("identity-test", "identity-test@example.com", "unused",
                Set.of(Role.STUDENT));
        user.setId(UUID.randomUUID());
        JwtService identityJwtService = new JwtService(new JwtProperties(TEST_SECRET, ISSUER, 900));
        String identityToken = identityJwtService.generateToken(user);

        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + identityToken)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void authorizationHeaderIsForwardedUnchangedToDownstream() {
        String token = signedToken(TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                Instant.now().plusSeconds(300), List.of("STUDENT"));
        String authorization = "Bearer " + token;
        MOCK_DOWNSTREAM.clearCapturedRequest();

        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .exchange()
                .expectStatus().isNoContent();

        assertThat(MOCK_DOWNSTREAM.capturedAuthorization()).isEqualTo(authorization);
        assertThat(MOCK_DOWNSTREAM.capturedPath()).isEqualTo("/api/v1/enrollments/my");
    }

    @Test
    void invalidSignatureIsRejected() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        "different-secret-key-at-least-32bytes",
                        ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), List.of("STUDENT")))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void expiredJwtIsRejected() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().minusSeconds(60), List.of("STUDENT")))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void jwtWithoutExpirationIsRejected() {
        expectUnauthorized(signedTokenWithClaims(
                TEST_SECRET, ISSUER, JWSAlgorithm.HS256, null, Instant.now(), null,
                List.of("STUDENT"), true));
    }

    @Test
    void jwtWithoutIssuedAtIsRejected() {
        expectUnauthorized(signedTokenWithClaims(
                TEST_SECRET, ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), null,
                null, List.of("STUDENT"), true));
    }

    @Test
    void futureIssuedAtBeyondClockSkewIsRejected() {
        expectUnauthorized(signedTokenWithClaims(
                TEST_SECRET, ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300),
                Instant.now().plusSeconds(120), null, List.of("STUDENT"), true));
    }

    @Test
    void futureIssuedAtWithinClockSkewIsAccepted() {
        expectAuthenticated(signedTokenWithClaims(
                TEST_SECRET, ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300),
                Instant.now().plusSeconds(30), null, List.of("STUDENT"), true));
    }

    @Test
    void futureNotBeforeIsRejected() {
        expectUnauthorized(signedTokenWithClaims(
                TEST_SECRET, ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300),
                Instant.now(), Instant.now().plusSeconds(120), List.of("STUDENT"), true));
    }

    @Test
    void wrongIssuerIsRejected() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        TEST_SECRET, "wrong-issuer", JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), List.of("STUDENT")))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void invalidUuidSubjectsAreRejected() {
        for (String subject : List.of(" ", "not-a-uuid")) {
            expectUnauthorized(signedTokenWithIdentityClaims(subject, true, "gateway-test", true));
        }
        expectUnauthorized(signedTokenWithIdentityClaims(null, false, "gateway-test", true));
    }

    @Test
    void missingBlankAndMalformedUsernameClaimsAreRejected() {
        expectUnauthorized(signedTokenWithIdentityClaims(
                UUID.randomUUID().toString(), true, null, false));
        expectUnauthorized(signedTokenWithIdentityClaims(
                UUID.randomUUID().toString(), true, " ", true));
        expectUnauthorized(signedTokenWithIdentityClaims(
                UUID.randomUUID().toString(), true, 17, true));
    }

    @Test
    void unsupportedSigningAlgorithmIsRejected() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        HS384_SECRET, ISSUER, JWSAlgorithm.HS384,
                        Instant.now().plusSeconds(300), List.of("STUDENT")))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void studentTeacherAndAdminRolesMapToRoleAuthorities() {
        for (String role : List.of("STUDENT", "TEACHER", "ADMIN")) {
            Jwt jwt = Jwt.withTokenValue("test")
                    .header("alg", "HS256")
                    .subject(UUID.randomUUID().toString())
                    .claim("roles", List.of(role))
                    .build();

            assertThat(jwtAuthenticationConverter.convert(jwt).getAuthorities())
                    .containsExactly(new SimpleGrantedAuthority("ROLE_" + role));
        }
    }

    @Test
    void gatewayRejectsInvalidRoleClaims() {
        assertThatThrownBy(() -> jwtAuthenticationConverter.convert(jwtWithoutRoles()))
                .isInstanceOf(OAuth2AuthenticationException.class);
        for (Object roles : List.of(
                List.of(),
                "ADMIN",
                List.of("STUDENT", 7),
                Arrays.asList("STUDENT", null),
                List.of(" "),
                List.of("SUPERUSER")
        )) {
            assertThatThrownBy(() -> jwtAuthenticationConverter.convert(jwtWithRoles(roles)))
                    .isInstanceOf(OAuth2AuthenticationException.class);
        }
    }

    @Test
    void protectedRouteRejectsInvalidRoleTokens() {
        List<String> invalidTokens = List.of(
                signedTokenWithClaims(TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), Instant.now(), null, null, false),
                signedTokenWithClaims(TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), Instant.now(), null, List.of(), true),
                signedTokenWithClaims(TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), Instant.now(), null, "ADMIN", true),
                signedTokenWithClaims(TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), Instant.now(), null, List.of("SUPERUSER"), true)
        );

        invalidTokens.forEach(this::expectUnauthorized);
    }

    @Test
    void missingJwtSecretIsRejectedAtStartup() {
        assertInvalidSecurityContext("app.jwt.issuer=" + ISSUER);
    }

    @Test
    void shortJwtSecretIsRejectedAtStartup() {
        assertInvalidSecurityContext("app.jwt.secret=short-secret", "app.jwt.issuer=" + ISSUER);
    }

    @Test
    void blankJwtSecretIsRejectedAtStartup() {
        assertInvalidSecurityContext("app.jwt.secret=", "app.jwt.issuer=" + ISSUER);
    }

    @Test
    void missingIssuerIsRejectedAtStartup() {
        assertInvalidSecurityContext("app.jwt.secret=" + TEST_SECRET);
    }

    @Test
    void blankIssuerIsRejectedAtStartup() {
        assertInvalidSecurityContext("app.jwt.secret=" + TEST_SECRET, "app.jwt.issuer=");
    }

    @Test
    void malformedBearerTokenIsRejected() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void authenticatedTeacherCanPassGatewayMatcherForCourseMine() {
        webTestClient.get()
                .uri("/api/v1/courses/mine")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), List.of("TEACHER")))
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void corsAllowsConfiguredOrigin() {
        webTestClient.options()
                .uri("/actuator/health")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000");
    }

    @Test
    void correlationIdIsPreservedInForwardedRequestAndGatewayResponse() {
        UUID validId = UUID.randomUUID();
        MOCK_DOWNSTREAM.clearCapturedRequest();

        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), List.of("STUDENT")))
                .header("X-Correlation-Id", validId.toString())
                .exchange()
                .expectStatus().isNoContent()
                .expectHeader().valueEquals("X-Correlation-Id", validId.toString());

        assertThat(MOCK_DOWNSTREAM.capturedCorrelationId()).isEqualTo(validId.toString());
    }

    @Test
    void missingCorrelationIdIsGeneratedAndForwarded() {
        AtomicReference<String> responseCorrelationId = new AtomicReference<>();
        MOCK_DOWNSTREAM.clearCapturedRequest();

        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(
                        TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                        Instant.now().plusSeconds(300), List.of("STUDENT")))
                .exchange()
                .expectStatus().isNoContent()
                .expectHeader().value("X-Correlation-Id", responseCorrelationId::set);

        UUID.fromString(responseCorrelationId.get());
        assertThat(MOCK_DOWNSTREAM.capturedCorrelationId()).isEqualTo(responseCorrelationId.get());
    }

    private String signedToken(
            String secret,
            String issuer,
            JWSAlgorithm algorithm,
            Instant expiration,
            List<String> roles
    ) {
        return signedTokenWithClaims(secret, issuer, algorithm, expiration, Instant.now(),
                null, roles, true);
    }

    private String signedTokenWithClaims(
            String secret,
            String issuer,
            JWSAlgorithm algorithm,
            Instant expiration,
            Instant issuedAt,
            Instant notBefore,
            Object roles,
            boolean includeRoles
    ) {
        return signedTokenWithIdentityClaims(secret, issuer, algorithm, expiration, issuedAt,
                notBefore, roles, includeRoles, UUID.randomUUID().toString(), true,
                "gateway-test", true);
    }

    private String signedTokenWithIdentityClaims(
            String subject,
            boolean includeSubject,
            Object username,
            boolean includeUsername
    ) {
        return signedTokenWithIdentityClaims(TEST_SECRET, ISSUER, JWSAlgorithm.HS256,
                Instant.now().plusSeconds(300), Instant.now(), null, List.of("STUDENT"), true,
                subject, includeSubject, username, includeUsername);
    }

    private String signedTokenWithIdentityClaims(
            String secret,
            String issuer,
            JWSAlgorithm algorithm,
            Instant expiration,
            Instant issuedAt,
            Instant notBefore,
            Object roles,
            boolean includeRoles,
            String subject,
            boolean includeSubject,
            Object username,
            boolean includeUsername
    ) {
        try {
            JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                    .issuer(issuer);
            if (includeSubject) {
                claimsBuilder.claim("sub", subject);
            }
            if (includeUsername) {
                claimsBuilder.claim("username", username);
            }
            if (includeRoles) {
                claimsBuilder.claim("roles", roles);
            }
            if (issuedAt != null) {
                claimsBuilder.issueTime(Date.from(issuedAt));
            }
            if (expiration != null) {
                claimsBuilder.expirationTime(Date.from(expiration));
            }
            if (notBefore != null) {
                claimsBuilder.notBeforeTime(Date.from(notBefore));
            }
            JWTClaimsSet claims = claimsBuilder.build();
            SignedJWT signedJWT = new SignedJWT(new JWSHeader(algorithm), claims);
            signedJWT.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
            return signedJWT.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException("Failed to create test JWT", exception);
        }
    }

    private void expectUnauthorized(String token) {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isUnauthorized();
    }

    private void expectAuthenticated(String token) {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isNoContent();
    }

    private Jwt jwtWithoutRoles() {
        return Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    private Jwt jwtWithRoles(Object roles) {
        return Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("roles", roles)
                .build();
    }

    private void assertInvalidSecurityContext(String... properties) {
        new ApplicationContextRunner()
                .withUserConfiguration(GatewaySecurityConfiguration.class)
                .withPropertyValues(properties)
                .run(context -> assertThat(context).hasFailed());
    }

    private static final class MockDownstream implements AutoCloseable {
        private final HttpServer server;
        private final AtomicReference<String> authorization = new AtomicReference<>();
        private final AtomicReference<String> correlationId = new AtomicReference<>();
        private final AtomicReference<String> path = new AtomicReference<>();

        private MockDownstream(HttpServer server) {
            this.server = server;
        }

        static MockDownstream start() {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                MockDownstream mock = new MockDownstream(server);
                server.createContext("/", exchange -> {
                    mock.authorization.set(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
                    mock.correlationId.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
                    mock.path.set(exchange.getRequestURI().toString());
                    exchange.sendResponseHeaders(204, -1);
                    exchange.close();
                });
                server.start();
                return mock;
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to start mock Gateway downstream", exception);
            }
        }

        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        String capturedAuthorization() {
            return authorization.get();
        }

        String capturedCorrelationId() {
            return correlationId.get();
        }

        String capturedPath() {
            return path.get();
        }

        void clearCapturedRequest() {
            authorization.set(null);
            correlationId.set(null);
            path.set(null);
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
