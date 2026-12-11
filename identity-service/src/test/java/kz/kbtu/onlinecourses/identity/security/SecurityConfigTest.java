package kz.kbtu.onlinecourses.identity.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityConfigTest {

    private static final String SECRET = "012345678901234567890123456789012345678901234567";
    private static final String ISSUER = "online-courses-identity";

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void acceptsTokenIssuedByIdentityJwtService() {
        User user = new User("security-test", "security-test@example.com", "unused",
                Set.of(Role.STUDENT, Role.TEACHER, Role.ADMIN));
        user.setId(UUID.randomUUID());

        String token = new JwtService(new JwtProperties(SECRET, ISSUER, 900)).generateToken(user);
        Jwt decoded = decoder().decode(token);

        assertThat(decoded.getSubject()).isEqualTo(user.getId().toString());
        assertThat(decoded.getClaimAsString("username")).isEqualTo(user.getUsername());
        assertThat(decoded.getClaimAsStringList("roles"))
                .containsExactlyInAnyOrder("STUDENT", "TEACHER", "ADMIN");
        assertThat(authorities(securityConfig.jwtAuthenticationConverter().convert(decoded)))
                .containsExactlyInAnyOrder(
                "ROLE_STUDENT", "ROLE_TEACHER", "ROLE_ADMIN");
    }

    @Test
    void rejectsTokenWithoutExpiration() throws Exception {
        assertRejected(signedToken(ISSUER, null, Instant.now(), null, List.of("STUDENT")));
    }

    @Test
    void rejectsTokenWithoutIssuedAt() throws Exception {
        assertRejected(signedToken(ISSUER, Instant.now().plusSeconds(300), null, null,
                List.of("STUDENT")));
    }

    @Test
    void rejectsTokensWithMissingBlankOrMalformedUuidSubjects() throws Exception {
        assertRejected(signedTokenWithIdentityClaims(
                ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), Instant.now(),
                null, List.of("STUDENT"), null, false, "security-test", true));
        assertRejected(signedTokenWithIdentityClaims(
                ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), Instant.now(),
                null, List.of("STUDENT"), " ", true, "security-test", true));
        assertRejected(signedTokenWithIdentityClaims(
                ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), Instant.now(),
                null, List.of("STUDENT"), "not-a-uuid", true, "security-test", true));
    }

    @Test
    void rejectsTokensWithMissingBlankOrMalformedUsernameClaims() throws Exception {
        assertRejected(signedTokenWithIdentityClaims(
                ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), Instant.now(),
                null, List.of("STUDENT"), UUID.randomUUID().toString(), true, null, false));
        assertRejected(signedTokenWithIdentityClaims(
                ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), Instant.now(),
                null, List.of("STUDENT"), UUID.randomUUID().toString(), true, " ", true));
        assertRejected(signedTokenWithIdentityClaims(
                ISSUER, JWSAlgorithm.HS256, Instant.now().plusSeconds(300), Instant.now(),
                null, List.of("STUDENT"), UUID.randomUUID().toString(), true, 17, true));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        assertRejected(signedToken(ISSUER, Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(300), null, List.of("STUDENT")));
    }

    @Test
    void rejectsIssuedAtMoreThanSixtySecondsInTheFuture() throws Exception {
        assertRejected(signedToken(ISSUER, Instant.now().plusSeconds(300),
                Instant.now().plusSeconds(120), null, List.of("STUDENT")));
    }

    @Test
    void acceptsIssuedAtWithinSixtySecondClockSkew() throws Exception {
        Jwt decoded = decoder().decode(signedToken(ISSUER, Instant.now().plusSeconds(300),
                Instant.now().plusSeconds(30), null, List.of("STUDENT")));

        assertThat(decoded.getIssuedAt()).isNotNull();
    }

    @Test
    void rejectsTokenBeforeNotBeforeTime() throws Exception {
        assertRejected(signedToken(ISSUER, Instant.now().plusSeconds(300), Instant.now(),
                Instant.now().plusSeconds(120), List.of("STUDENT")));
    }

    @Test
    void rejectsWrongIssuer() throws Exception {
        assertRejected(signedToken("wrong-issuer", Instant.now().plusSeconds(300),
                Instant.now(), null, List.of("STUDENT")));
    }

    @Test
    void rejectsUnsupportedSigningAlgorithm() throws Exception {
        assertRejected(signedToken(ISSUER, JWSAlgorithm.HS384, Instant.now().plusSeconds(300),
                Instant.now(), null, List.of("STUDENT")));
    }

    @Test
    void mapsOnlySupportedRolesAndRejectsInvalidRoleClaims() {
        JwtAuthenticationConverter converter = securityConfig.jwtAuthenticationConverter();
        assertThat(authorities(converter.convert(jwtWithRoles(List.of("STUDENT", "TEACHER", "ADMIN")))))
                .containsExactlyInAnyOrder("ROLE_STUDENT", "ROLE_TEACHER", "ROLE_ADMIN");
        assertThat(authorities(converter.convert(jwtWithRoles(List.of("STUDENT", "STUDENT")))))
                .containsExactly("ROLE_STUDENT");

        assertRejectedRoleClaim(converter, jwtWithoutRoles());
        assertRejectedRoleClaim(converter, jwtWithRoles(List.of()));
        assertRejectedRoleClaim(converter, jwtWithRoles("ADMIN"));
        assertRejectedRoleClaim(converter, jwtWithRoles(List.of("STUDENT", 7)));
        assertRejectedRoleClaim(converter, jwtWithRoles(Arrays.asList("STUDENT", null)));
        assertRejectedRoleClaim(converter, jwtWithRoles(List.of(" ")));
        assertRejectedRoleClaim(converter, jwtWithRoles(List.of("SUPERUSER")));
    }

    private JwtDecoder decoder() {
        return securityConfig.jwtDecoder(new JwtProperties(SECRET, ISSUER, 900));
    }

    private void assertRejected(String token) {
        assertThatThrownBy(() -> decoder().decode(token))
                .isInstanceOf(JwtException.class);
    }

    private String signedToken(
            String issuer,
            Instant expiration,
            Instant issuedAt,
            Instant notBefore,
            Object roles
    ) throws Exception {
        return signedToken(issuer, JWSAlgorithm.HS256, expiration, issuedAt, notBefore, roles);
    }

    private String signedToken(
            String issuer,
            JWSAlgorithm algorithm,
            Instant expiration,
            Instant issuedAt,
            Instant notBefore,
            Object roles
    ) throws Exception {
        return signedTokenWithIdentityClaims(issuer, algorithm, expiration, issuedAt, notBefore,
                roles, UUID.randomUUID().toString(), true, "security-test", true);
    }

    private String signedTokenWithIdentityClaims(
            String issuer,
            JWSAlgorithm algorithm,
            Instant expiration,
            Instant issuedAt,
            Instant notBefore,
            Object roles,
            String subject,
            boolean includeSubject,
            Object username,
            boolean includeUsername
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(issuer);
        if (includeSubject) {
            claims.claim("sub", subject);
        }
        if (includeUsername) {
            claims.claim("username", username);
        }
        if (roles != null) {
            claims.claim("roles", roles);
        }
        if (expiration != null) {
            claims.expirationTime(Date.from(expiration));
        }
        if (issuedAt != null) {
            claims.issueTime(Date.from(issuedAt));
        }
        if (notBefore != null) {
            claims.notBeforeTime(Date.from(notBefore));
        }

        SignedJWT signedJWT = new SignedJWT(new JWSHeader(algorithm), claims.build());
        signedJWT.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return signedJWT.serialize();
    }

    private Jwt jwtWithoutRoles() {
        return jwtWithRoles(null);
    }

    private Jwt jwtWithRoles(Object roles) {
        Jwt.Builder builder = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
        if (roles != null) {
            builder.claim("roles", roles);
        }
        return builder.build();
    }

    private void assertRejectedRoleClaim(JwtAuthenticationConverter converter, Jwt jwt) {
        assertThatThrownBy(() -> converter.convert(jwt))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    private Collection<String> authorities(
            AbstractAuthenticationToken token
    ) {
        return token.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }
}
