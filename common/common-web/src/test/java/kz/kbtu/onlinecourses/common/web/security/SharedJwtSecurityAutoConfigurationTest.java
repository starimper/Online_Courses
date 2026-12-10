package kz.kbtu.onlinecourses.common.web.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SharedJwtSecurityAutoConfigurationTest {

    private static final String SECRET = "shared-test-secret-with-at-least-32-bytes";
    private static final String ISSUER = "online-courses-identity";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SharedJwtSecurityAutoConfiguration.class))
            .withPropertyValues(
                    "JWT_SECRET=" + SECRET,
                    "app.jwt.issuer=" + ISSUER
            );

    @Test
    void isRegisteredForSpringBootAutoConfigurationDiscovery() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader())
                .getCandidates())
                .contains(SharedJwtSecurityAutoConfiguration.class.getName());
    }

    @Test
    void decodesIdentityCompatibleHs256Token() throws Exception {
        contextRunner.run(context -> {
            Jwt jwt = context.getBean(JwtDecoder.class).decode(token(
                    SECRET, JWSAlgorithm.HS256, ISSUER, Instant.now().plusSeconds(300),
                    Instant.now().minusSeconds(1), List.of("STUDENT")
            ));

            assertThat(jwt.getClaimAsString("iss")).isEqualTo(ISSUER);
            assertThat(jwt.getSubject()).isEqualTo(UUID.fromString(jwt.getSubject()).toString());
            assertThat(jwt.getClaimAsString("username")).isEqualTo("jwt-test-user");
            assertThat(jwt.getClaimAsStringList("roles")).containsExactly("STUDENT");
            assertThat(jwt.getIssuedAt()).isNotNull();
            assertThat(jwt.getExpiresAt()).isNotNull();
        });
    }

    @Test
    void signsAndVerifiesUtf8SecretByByteLength() throws Exception {
        String utf8Secret = "é".repeat(16);
        String compatibleToken = token(
                utf8Secret, JWSAlgorithm.HS256, ISSUER, Instant.now().plusSeconds(300),
                Instant.now(), List.of("STUDENT")
        );

        contextRunner.withPropertyValues("JWT_SECRET=" + utf8Secret)
                .run(context -> assertThat(context.getBean(JwtDecoder.class).decode(compatibleToken))
                        .isNotNull());
    }

    @Test
    void rejectsInvalidSignature() throws Exception {
        String invalidToken = token(
                "different-test-secret-with-at-least-32-bytes",
                JWSAlgorithm.HS256, ISSUER, Instant.now().plusSeconds(300),
                Instant.now(), List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(invalidToken)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        String expiredToken = token(
                SECRET, JWSAlgorithm.HS256, ISSUER, Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(300), List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(expiredToken)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsWrongIssuer() throws Exception {
        String wrongIssuerToken = token(
                SECRET, JWSAlgorithm.HS256, "another-issuer", Instant.now().plusSeconds(300),
                Instant.now(), List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(wrongIssuerToken)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsUnsupportedAlgorithm() throws Exception {
        String longerSecret = "shared-test-secret-with-at-least-48-bytes-for-hs384";
        String hs384Token = token(
                longerSecret, JWSAlgorithm.HS384, ISSUER, Instant.now().plusSeconds(300),
                Instant.now(), List.of("STUDENT")
        );

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(SharedJwtSecurityAutoConfiguration.class))
                .withPropertyValues(
                        "JWT_SECRET=" + longerSecret,
                        "app.jwt.issuer=" + ISSUER
                )
                .run(context -> assertThatThrownBy(
                        () -> context.getBean(JwtDecoder.class).decode(hs384Token)
                ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsTokenWithoutExpiration() throws Exception {
        String tokenWithoutExpiration = token(
                SECRET, JWSAlgorithm.HS256, ISSUER, null, Instant.now(), List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(tokenWithoutExpiration)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsTokenWithoutIssuedAt() throws Exception {
        String tokenWithoutIssuedAt = token(
                SECRET, JWSAlgorithm.HS256, ISSUER, Instant.now().plusSeconds(300),
                null, List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(tokenWithoutIssuedAt)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsTokenWithoutSubject() throws Exception {
        assertInvalidSubject(tokenWithSubject(null, false));
    }

    @Test
    void rejectsTokenWithNullSubject() throws Exception {
        assertInvalidSubject(tokenWithSubject(null, true));
    }

    @Test
    void rejectsTokenWithBlankSubject() throws Exception {
        assertInvalidSubject(tokenWithSubject(" ", true));
    }

    @Test
    void rejectsTokenWithMalformedUuidSubject() throws Exception {
        assertInvalidSubject(tokenWithSubject("not-a-uuid", true));
    }

    @Test
    void acceptsTokenWithUuidSubject() throws Exception {
        UUID subject = UUID.fromString("548f0a8c-82f5-4e16-a1cd-7b6dc97d2210");
        String validToken = tokenWithSubject(subject.toString(), true);

        contextRunner.run(context -> assertThat(context.getBean(JwtDecoder.class)
                        .decode(validToken).getSubject())
                .isEqualTo(subject.toString()));
    }

    @Test
    void rejectsTokenWithoutUsername() throws Exception {
        assertInvalidUsername(tokenWithUsername(null, false));
    }

    @Test
    void rejectsTokenWithBlankUsername() throws Exception {
        assertInvalidUsername(tokenWithUsername(" ", true));
    }

    @Test
    void rejectsTokenWithNonStringUsername() throws Exception {
        assertInvalidUsername(tokenWithUsername(17, true));
    }

    @Test
    void rejectsTokenWithFutureIssuedAt() throws Exception {
        String futureIssuedToken = token(
                SECRET, JWSAlgorithm.HS256, ISSUER, Instant.now().plusSeconds(300),
                Instant.now().plusSeconds(120), List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(futureIssuedToken)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void rejectsTokenWithFutureNotBeforeTime() throws Exception {
        String notYetValidToken = token(
                SECRET, JWSAlgorithm.HS256, ISSUER, Instant.now().plusSeconds(300),
                Instant.now(), Instant.now().plusSeconds(120), List.of("STUDENT")
        );

        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(notYetValidToken)
        ).isInstanceOf(JwtException.class));
    }

    @Test
    void sharedAuthenticationConverterRejectsUnsupportedRolesAsInvalidAuthentication() {
        contextRunner.run(context -> {
            Jwt jwt = Jwt.withTokenValue("test")
                    .header("alg", "HS256")
                    .subject(UUID.randomUUID().toString())
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(300))
                    .claim("roles", List.of("SUPERUSER"))
                    .build();

            assertThatThrownBy(() -> context.getBean(JwtAuthenticationConverter.class).convert(jwt))
                    .isInstanceOf(OAuth2AuthenticationException.class);
        });
    }

    @Test
    void sharedAuthenticationConverterRejectsMissingEmptyAndMalformedRoles() {
        Jwt missingRoles = jwtWithoutRoles();
        Jwt emptyRoles = jwtWithRoles(List.of());
        Jwt nonArrayRoles = jwtWithRoles("STUDENT");
        Jwt nonStringRole = jwtWithRoles(List.of("STUDENT", 17));

        contextRunner.run(context -> {
            JwtAuthenticationConverter converter = context.getBean(JwtAuthenticationConverter.class);
            for (Jwt jwt : List.of(missingRoles, emptyRoles, nonArrayRoles, nonStringRole)) {
                assertThatThrownBy(() -> converter.convert(jwt))
                        .isInstanceOf(OAuth2AuthenticationException.class);
            }
        });
    }

    @Test
    void missingSecretFailsApplicationContextStartup() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(SharedJwtSecurityAutoConfiguration.class))
                .withPropertyValues("app.jwt.issuer=" + ISSUER)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void blankSecretFailsApplicationContextStartup() {
        contextRunner.withPropertyValues("JWT_SECRET= ")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shortUtf8SecretFailsApplicationContextStartup() {
        contextRunner.withPropertyValues("JWT_SECRET=" + "é".repeat(15))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void missingIssuerFailsApplicationContextStartup() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(SharedJwtSecurityAutoConfiguration.class))
                .withPropertyValues("JWT_SECRET=" + SECRET)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void blankIssuerFailsApplicationContextStartup() {
        contextRunner.withPropertyValues("app.jwt.issuer= ")
                .run(context -> assertThat(context).hasFailed());
    }

    private String token(
            String secret,
            JWSAlgorithm algorithm,
            String issuer,
            Instant expiresAt,
            Instant issuedAt,
            List<String> roles
    ) throws Exception {
        return token(secret, algorithm, issuer, expiresAt, issuedAt, null, roles);
    }

    private String token(
            String secret,
            JWSAlgorithm algorithm,
            String issuer,
            Instant expiresAt,
            Instant issuedAt,
            Instant notBeforeTime,
            List<String> roles
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(UUID.randomUUID().toString())
                .claim("username", "jwt-test-user")
                .claim("roles", roles);
        if (issuedAt != null) {
            claims.issueTime(Date.from(issuedAt));
        }
        if (expiresAt != null) {
            claims.expirationTime(Date.from(expiresAt));
        }
        if (notBeforeTime != null) {
            claims.notBeforeTime(Date.from(notBeforeTime));
        }

        SignedJWT signedJwt = new SignedJWT(new JWSHeader(algorithm), claims.build());
        signedJwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return signedJwt.serialize();
    }

    private String tokenWithSubject(String subject, boolean includeSubject) throws Exception {
        return tokenWithIdentityClaims(subject, includeSubject, "jwt-test-user", true);
    }

    private String tokenWithUsername(Object username, boolean includeUsername) throws Exception {
        return tokenWithIdentityClaims(UUID.randomUUID().toString(), true, username, includeUsername);
    }

    private String tokenWithIdentityClaims(
            Object subject,
            boolean includeSubject,
            Object username,
            boolean includeUsername
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .claim("roles", List.of("STUDENT"))
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(Instant.now().plusSeconds(300)));
        if (includeSubject) {
            claims.claim("sub", subject);
        }
        if (includeUsername) {
            claims.claim("username", username);
        }

        SignedJWT signedJwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
        signedJwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return signedJwt.serialize();
    }

    private void assertInvalidSubject(String token) {
        contextRunner.run(context -> assertThatThrownBy(
                () -> context.getBean(JwtDecoder.class).decode(token)
        ).isInstanceOfSatisfying(JwtValidationException.class, exception ->
                assertThat(exception.getErrors())
                        .extracting(OAuth2Error::getErrorCode)
                        .contains("invalid_token")));
    }

    private void assertInvalidUsername(String token) {
        contextRunner.run(context -> assertThatThrownBy(
        () -> context.getBean(JwtDecoder.class).decode(token)
        ).isInstanceOfSatisfying(JwtValidationException.class, exception ->
        assertThat(exception.getErrors())
                .extracting(OAuth2Error::getErrorCode)
                .contains("invalid_token")));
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

    private Jwt jwtWithoutRoles() {
        return Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }
}
