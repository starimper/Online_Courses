package kz.kbtu.onlinecourses.identity.controller;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import kz.kbtu.onlinecourses.identity.dto.UpdateRolesRequest;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.security.JwtConfig;
import kz.kbtu.onlinecourses.identity.security.SecurityConfig;
import kz.kbtu.onlinecourses.identity.service.AuthService;
import kz.kbtu.onlinecourses.identity.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtConfig.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "JWT_SECRET=01234567890123456789012345678901",
        "app.jwt.secret=01234567890123456789012345678901",
        "app.jwt.issuer=test-issuer"
})
class UserControllerTest {
    private static final String JWT_SECRET = "01234567890123456789012345678901";
    private static final String WRONG_JWT_SECRET = "different-test-secret-that-is-at-least-32-bytes-long";
    private static final String HS384_JWT_SECRET =
            "012345678901234567890123456789012345678901234567";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AuthService authService;

    @Test
    void getCurrentUserWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCurrentUserWithJwtReturnsOk() throws Exception {
        UUID userId = UUID.randomUUID();
        UserResponse response = new UserResponse(
                userId,
                "student1",
                "student1@example.com",
                Set.of("STUDENT"),
                Instant.now()
        );
        when(userService.getUserById(userId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/users/me")
                        .with(jwt().jwt(token -> token.subject(userId.toString())
                                .claim("roles", List.of("STUDENT")))))
                .andExpect(status().isOk());

        verify(userService).getUserById(userId);
    }

    @Test
    void getAllUsersWithoutAdminRoleReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/users")
                        .with(jwt().jwt(token -> token.claim("roles", List.of("STUDENT")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAllUsersWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getAllUsersWithAdminRoleReturnsOk() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());

        verify(userService).getAllUsers();
    }

    @Test
    void getUserByIdWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotGetTheirOwnUserById() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/users/{id}", userId)
                        .with(jwt().jwt(token -> token.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherCannotGetUserById() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}", UUID.randomUUID())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanGetUserById() throws Exception {
        UUID userId = UUID.randomUUID();
        UserResponse response = new UserResponse(
                userId,
                "student1",
                "student1@example.com",
                Set.of("STUDENT"),
                Instant.now()
        );
        when(userService.getUserById(userId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/users/{id}", userId)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());

        verify(userService).getUserById(userId);
    }

    @Test
    void bearerTokenWithInvalidSignatureReturnsUnauthorized() throws Exception {
        assertProtectedRequestRejects(
                signedToken(WRONG_JWT_SECRET, JWSAlgorithm.HS256, List.of("STUDENT"), true));
    }

    @Test
    void bearerTokenWithUnsupportedAlgorithmReturnsUnauthorized() throws Exception {
        assertProtectedRequestRejects(
                signedToken(HS384_JWT_SECRET, JWSAlgorithm.HS384, List.of("STUDENT"), true));
    }

    @Test
    void bearerTokenWithoutRolesReturnsUnauthorized() throws Exception {
        assertProtectedRequestRejects(signedToken(JWT_SECRET, JWSAlgorithm.HS256, null, false));
    }

    @Test
    void bearerTokenWithEmptyRolesReturnsUnauthorized() throws Exception {
        assertProtectedRequestRejects(
                signedToken(JWT_SECRET, JWSAlgorithm.HS256, List.of(), true));
    }

    @Test
    void bearerTokenWithUnsupportedRoleReturnsUnauthorized() throws Exception {
        assertProtectedRequestRejects(
                signedToken(JWT_SECRET, JWSAlgorithm.HS256, List.of("SUPERUSER"), true));
    }

    @Test
    void bearerTokenWithMalformedRolesReturnsUnauthorized() throws Exception {
        assertProtectedRequestRejects(
                signedToken(JWT_SECRET, JWSAlgorithm.HS256, Map.of("role", "STUDENT"), true));
    }

    @Test
    void updateUserRolesWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(patch("/api/v1/users/{id}/roles", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRolesRequestBody()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotUpdateUserRoles() throws Exception {
        mockMvc.perform(patch("/api/v1/users/{id}/roles", UUID.randomUUID())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRolesRequestBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherCannotUpdateUserRoles() throws Exception {
        mockMvc.perform(patch("/api/v1/users/{id}/roles", UUID.randomUUID())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRolesRequestBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanUpdateUserRoles() throws Exception {
        UUID userId = UUID.randomUUID();
        UpdateRolesRequest request = new UpdateRolesRequest(Set.of(Role.TEACHER));
        UserResponse response = new UserResponse(
                userId,
                "student1",
                "student1@example.com",
                Set.of("TEACHER"),
                Instant.now()
        );
        when(userService.updateUserRoles(userId, request)).thenReturn(response);

        mockMvc.perform(patch("/api/v1/users/{id}/roles", userId)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRolesRequestBody()))
                .andExpect(status().isOk());

        verify(userService).updateUserRoles(userId, request);
    }

    private void assertProtectedRequestRejects(String token) throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String signedToken(
            String secret,
            JWSAlgorithm algorithm,
            Object roles,
            boolean includeRoles
    ) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer("test-issuer")
                .subject(UUID.randomUUID().toString())
                .claim("username", "security-test")
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(300)));
        if (includeRoles) {
            claims.claim("roles", roles);
        }

        SignedJWT signedJwt = new SignedJWT(new JWSHeader(algorithm), claims.build());
        signedJwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return signedJwt.serialize();
    }

    private String updateRolesRequestBody() {
        return """
                {
                  "roles": ["TEACHER"]
                }
                """;
    }

}
