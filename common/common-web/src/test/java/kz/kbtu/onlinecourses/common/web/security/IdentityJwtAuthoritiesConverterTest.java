package kz.kbtu.onlinecourses.common.web.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityJwtAuthoritiesConverterTest {

    private final IdentityJwtAuthoritiesConverter converter = new IdentityJwtAuthoritiesConverter();

    @Test
    void mapsIdentityRolesToSpringRoleAuthorities() {
        assertThat(authorities("STUDENT", "TEACHER", "ADMIN"))
                .containsExactlyInAnyOrder("ROLE_STUDENT", "ROLE_TEACHER", "ROLE_ADMIN");
    }

    @Test
    void missingRolesIsRejected() {
        assertThatThrownBy(() -> converter.convert(jwtWithoutRoles()))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void emptyRolesIsRejected() {
        assertThatThrownBy(() -> converter.convert(jwt("roles", List.of())))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void malformedRolesClaimIsRejected() {
        assertThatThrownBy(() -> converter.convert(jwt("roles", "ADMIN")))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> converter.convert(jwt("roles", List.of("STUDENT", 7))))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> converter.convert(jwt("roles", List.of(" "))))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void unknownRolesAreRejected() {
        assertThatThrownBy(() -> converter.convert(jwt("roles", List.of("SUPERUSER"))))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void nullRoleEntryIsRejected() {
        assertThatThrownBy(() -> converter.convert(jwt("roles", Arrays.asList("STUDENT", null))))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void duplicateRolesProduceOnlyOneAuthority() {
        assertThat(authorities("STUDENT", "STUDENT"))
                .containsExactly("ROLE_STUDENT");
    }

    private Set<String> authorities(String... roles) {
        return converter.convert(jwt("roles", List.of(roles)))
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }

    private Jwt jwtWithoutRoles() {
        return Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("test-subject")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    private Jwt jwt(String claimName, Object claimValue) {
        return Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("test-subject")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim(claimName, claimValue)
                .build();
    }
}
