package kz.kbtu.onlinecourses.identity;

import kz.kbtu.onlinecourses.identity.dto.AuthResponse;
import kz.kbtu.onlinecourses.identity.dto.LoginRequest;
import kz.kbtu.onlinecourses.identity.dto.RegisterRequest;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
class IdentityServiceIntegrationTest {
    private static final String TEST_PASSWORD = "Password123!";
    private static final String TEST_JWT_SECRET = "01234567890123456789012345678901";

    @Container
    private static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private TestRestTemplate restTemplate;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("JWT_SECRET", () -> TEST_JWT_SECRET);
        registry.add("app.jwt.secret", () -> TEST_JWT_SECRET);
    }

    @Test
    void registrationCreatesUser() {
        RegisterRequest request = newRegisterRequest();

        ResponseEntity<UserResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/register",
                request,
                UserResponse.class
        );

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(request.username(), response.getBody().username());
    }

    @Test
    void loginWithCorrectPasswordReturnsToken() {
        RegisterRequest request = registerNewUser();

        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(request.username(), TEST_PASSWORD),
                AuthResponse.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertNotNull(response.getBody().accessToken());
        assertEquals("Bearer", response.getBody().tokenType());
        assertEquals(900, response.getBody().expiresIn());
    }

    @Test
    void loginWithWrongPasswordReturnsUnauthorized() {
        RegisterRequest request = registerNewUser();

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(request.username(), "WrongPassword!"),
                String.class
        );

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void currentUserWithTokenReturnsUser() {
        RegisterRequest request = registerNewUser();
        AuthResponse loginResponse = login(request.username(), TEST_PASSWORD);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(loginResponse.accessToken());

        ResponseEntity<UserResponse> response = restTemplate.exchange(
                "/api/v1/users/me",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                UserResponse.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(request.username(), response.getBody().username());
    }

    @Test
    void currentUserWithoutTokenReturnsUnauthorized() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/api/v1/users/me",
                String.class
        );

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void duplicateUsernameOrEmailReturnsConflict() {
        RegisterRequest originalRequest = registerNewUser();
        RegisterRequest duplicateUsername = newRegisterRequest(
                originalRequest.username(),
                uniqueEmail()
        );
        RegisterRequest duplicateEmail = newRegisterRequest(
                uniqueUsername(),
                originalRequest.email()
        );

        ResponseEntity<String> usernameConflict = restTemplate.postForEntity(
                "/api/v1/auth/register",
                duplicateUsername,
                String.class
        );
        ResponseEntity<String> emailConflict = restTemplate.postForEntity(
                "/api/v1/auth/register",
                duplicateEmail,
                String.class
        );

        assertEquals(HttpStatus.CONFLICT, usernameConflict.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, emailConflict.getStatusCode());
    }

    private RegisterRequest registerNewUser() {
        RegisterRequest request = newRegisterRequest();
        ResponseEntity<UserResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/register",
                request,
                UserResponse.class
        );
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        return request;
    }

    private AuthResponse login(String username, String password) {
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(username, password),
                AuthResponse.class
        );
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private RegisterRequest newRegisterRequest() {
        return newRegisterRequest(uniqueUsername(), uniqueEmail());
    }

    private RegisterRequest newRegisterRequest(String username, String email) {
        return new RegisterRequest(username, email, TEST_PASSWORD);
    }

    private String uniqueUsername() {
        return "it" + UUID.randomUUID().toString().replace("-", "");
    }

    private String uniqueEmail() {
        return "it" + UUID.randomUUID().toString().replace("-", "") + "@example.com";
    }
}
