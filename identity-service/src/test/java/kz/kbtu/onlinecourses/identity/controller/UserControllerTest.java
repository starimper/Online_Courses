package kz.kbtu.onlinecourses.identity.controller;

import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import kz.kbtu.onlinecourses.identity.security.JwtConfig;
import kz.kbtu.onlinecourses.identity.security.SecurityConfig;
import kz.kbtu.onlinecourses.identity.service.AuthService;
import kz.kbtu.onlinecourses.identity.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtConfig.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=01234567890123456789012345678901",
        "app.jwt.issuer=test-issuer"
})
class UserControllerTest {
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
                        .with(jwt().jwt(token -> token.subject(userId.toString()))))
                .andExpect(status().isOk());
    }

    @Test
    void getAllUsersWithoutAdminRoleReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/users").with(jwt()))
                .andExpect(status().isForbidden());
    }
}
