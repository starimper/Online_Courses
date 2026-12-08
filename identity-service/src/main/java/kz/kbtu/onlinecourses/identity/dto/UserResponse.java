package kz.kbtu.onlinecourses.identity.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String username,
        String email,
        Set<String> roles,
        Instant createdAt
) {
}
