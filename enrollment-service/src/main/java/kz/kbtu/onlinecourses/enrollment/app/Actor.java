package kz.kbtu.onlinecourses.enrollment.app;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Set;
import java.util.UUID;

public record Actor(UUID id, Set<String> roles) {
    public static Actor from(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            throw new org.springframework.security.access.AccessDeniedException("A valid access token is required");
        }
        UUID subject;
        try { subject = UUID.fromString(token.getToken().getSubject()); }
        catch (RuntimeException invalidSubject) {
            throw new org.springframework.security.access.AccessDeniedException("Token subject must be a UUID");
        }
        var claimRoles = token.getToken().getClaimAsStringList("roles");
        return new Actor(subject, claimRoles == null ? Set.of() : Set.copyOf(claimRoles));
    }

    public boolean has(String role) { return roles.contains(role); }
}
