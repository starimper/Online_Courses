package kz.kbtu.onlinecourses.common.web.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class IdentityJwtAuthoritiesConverter
        implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final Map<String, String> ROLE_AUTHORITIES = Map.of(
            "STUDENT", "ROLE_STUDENT",
            "TEACHER", "ROLE_TEACHER",
            "ADMIN", "ROLE_ADMIN"
    );

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Object rolesClaim = jwt.getClaims().get("roles");
        if (rolesClaim == null) {
            throw new JwtException("JWT roles claim is required");
        }
        if (!(rolesClaim instanceof Collection<?> roles)) {
            throw new JwtException("JWT roles claim must be an array of role names");
        }
        if (roles.isEmpty()) {
            throw new JwtException("JWT roles claim must not be empty");
        }

        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (Object role : roles) {
            if (!(role instanceof String roleName) || roleName.isBlank()) {
                throw new JwtException("JWT roles claim must contain non-blank strings");
            }

            String authority = ROLE_AUTHORITIES.get(roleName);
            if (authority == null) {
                throw new JwtException("JWT roles claim contains an unsupported role");
            }
            authorities.add(new SimpleGrantedAuthority(authority));
        }
        return Set.copyOf(authorities);
    }
}
