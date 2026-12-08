package kz.kbtu.onlinecourses.identity.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.identity.entity.User;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.stream.Collectors;

@Service
public class JwtService {
    private final JwtProperties jwtProperties;
    private final byte[] signingKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        String secret = jwtProperties.secret();
        if (secret == null) {
            throw new IllegalStateException("JWT secret must contain at least 32 UTF-8 bytes");
        }

        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT secret must contain at least 32 UTF-8 bytes");
        }
        this.signingKey = secretBytes;
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(jwtProperties.issuer())
                .subject(user.getId().toString())
                .claim("username", user.getUsername())
                .claim("roles", user.getRoles().stream()
                        .map(role -> role.name())
                        .collect(Collectors.toList()))
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(jwtProperties.expirationSeconds())))
                .build();

        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS256),
                claims
        );

        try {
            signedJWT.sign(new MACSigner(signingKey));
            return signedJWT.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException("Failed to generate JWT", exception);
        }
    }
}
