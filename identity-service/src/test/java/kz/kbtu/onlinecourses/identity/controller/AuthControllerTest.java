package kz.kbtu.onlinecourses.identity.controller;

import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import kz.kbtu.onlinecourses.common.web.ConflictException;
import kz.kbtu.onlinecourses.identity.dto.AuthResponse;
import kz.kbtu.onlinecourses.identity.dto.LoginRequest;
import kz.kbtu.onlinecourses.identity.dto.RegisterRequest;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import kz.kbtu.onlinecourses.identity.security.JwtConfig;
import kz.kbtu.onlinecourses.identity.security.SecurityConfig;
import kz.kbtu.onlinecourses.identity.service.AuthService;
import kz.kbtu.onlinecourses.identity.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtConfig.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "JWT_SECRET=01234567890123456789012345678901",
        "app.jwt.secret=01234567890123456789012345678901",
        "app.jwt.issuer=test-issuer"
})
class AuthControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @Test
    void registerReturnsCreated() throws Exception {
        UserResponse response = new UserResponse(
                UUID.randomUUID(),
                "student1",
                "student1@example.com",
                Set.of("STUDENT"),
                Instant.now()
        );
        when(authService.register(any(RegisterRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student1",
                                  "email": "student1@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void loginReturnsOk() throws Exception {
        AuthResponse response = new AuthResponse(
                "test-token",
                "Bearer",
                900,
                UUID.randomUUID(),
                "student1",
                Set.of("STUDENT")
        );
        when(authService.login(any(LoginRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student1",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void registerWithInvalidRequestReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "",
                                  "email": "not-an-email",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerConflictReturnsConflict() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new ConflictException("Username already exists"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student1",
                                  "email": "student1@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isConflict());
    }
}
