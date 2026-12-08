
package kz.kbtu.onlinecourses.identity.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
            "test-secret-key-at-least-32-characters-long";

    private static final String ISSUER = "online-courses-identity";

    @Test
    void constructorShouldRejectShortSecret() {
        JwtProperties properties = new JwtProperties(
                "short-secret",
                ISSUER,
                900
        );

        assertThrows(
                IllegalStateException.class,
                () -> new JwtService(properties)
        );
    }

    @Test
    void generateTokenShouldUseHs256Algorithm() throws Exception {
        JwtService jwtService = createJwtService();
        User user = createUser();

        String token = jwtService.generateToken(user);
        SignedJWT signedJWT = SignedJWT.parse(token);

        assertEquals(
                JWSAlgorithm.HS256,
                signedJWT.getHeader().getAlgorithm()
        );
    }

    @Test
    void generateTokenShouldContainExpectedClaims() throws Exception {
        JwtService jwtService = createJwtService();
        User user = createUser();

        String token = jwtService.generateToken(user);
        SignedJWT signedJWT = SignedJWT.parse(token);

        assertEquals(
                ISSUER,
                signedJWT.getJWTClaimsSet().getIssuer()
        );

        assertEquals(
                user.getId().toString(),
                signedJWT.getJWTClaimsSet().getSubject()
        );

        assertEquals(
                user.getUsername(),
                signedJWT.getJWTClaimsSet().getStringClaim("username")
        );

        assertEquals(
                Set.of("STUDENT", "TEACHER"),
                Set.copyOf(
                        signedJWT.getJWTClaimsSet().getStringListClaim("roles")
                )
        );
    }

    @Test
    void generateTokenShouldHaveCorrectExpiration() throws Exception {
        JwtService jwtService = createJwtService();
        User user = createUser();

        String token = jwtService.generateToken(user);
        SignedJWT signedJWT = SignedJWT.parse(token);

        long issuedAt = signedJWT.getJWTClaimsSet()
                .getIssueTime().getTime();

        long expiration = signedJWT.getJWTClaimsSet()
                .getExpirationTime().getTime();

        assertEquals(900_000L, expiration - issuedAt);
    }

    @Test
    void generateTokenShouldHaveValidSignature() throws Exception {
        JwtService jwtService = createJwtService();
        User user = createUser();

        String token = jwtService.generateToken(user);
        SignedJWT signedJWT = SignedJWT.parse(token);

        MACVerifier verifier = new MACVerifier(
                SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        assertTrue(signedJWT.verify(verifier));
    }

    private JwtService createJwtService() {
        JwtProperties properties = new JwtProperties(
                SECRET,
                ISSUER,
                900
        );

        return new JwtService(properties);
    }

    private User createUser() {
        User user = new User(
                "teststudent",
                "teststudent@example.com",
                "encoded-password",
                Set.of(Role.STUDENT, Role.TEACHER)
        );

        user.setId(UUID.randomUUID());

        return user;
    }
}
