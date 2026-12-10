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
}
