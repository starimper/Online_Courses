package kz.kbtu.onlinecourses.identity.dto;

import jakarta.validation.constraints.NotEmpty;
import kz.kbtu.onlinecourses.identity.entity.Role;

import java.util.Set;

public record UpdateRolesRequest(
        @NotEmpty
        Set<Role> roles
) {
}
