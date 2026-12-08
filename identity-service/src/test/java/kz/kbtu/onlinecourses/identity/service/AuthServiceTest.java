
package kz.kbtu.onlinecourses.identity.service;

import kz.kbtu.onlinecourses.identity.dto.AuthResponse;
import kz.kbtu.onlinecourses.identity.dto.LoginRequest;
import kz.kbtu.onlinecourses.identity.dto.RegisterRequest;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import kz.kbtu.onlinecourses.identity.repository.UserRepository;
import kz.kbtu.onlinecourses.identity.security.JwtProperties;
import kz.kbtu.onlinecourses.identity.security.JwtService;
import kz.kbtu.onlinecourses.common.web.ConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties(
                "test-secret-key-at-least-32-characters-long",
                "online-courses-identity",
                900
        );

        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtService,
                jwtProperties
        );
    }

    @Test
    void registerShouldCreateStudentAndEncodePassword() {
        RegisterRequest request = new RegisterRequest(
                "student1",
                "student1@example.com",
                "Password123!"
        );

        UUID userId = UUID.randomUUID();
        Instant createdAt = Instant.now();

        when(userRepository.existsByUsername("student1")).thenReturn(false);
        when(userRepository.existsByEmail("student1@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded-password");

        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(userId);
            user.setCreatedAt(createdAt);
            return user;
        });

        UserResponse response = authService.register(request);

        assertEquals(userId, response.id());
        assertEquals("student1", response.username());
        assertEquals("student1@example.com", response.email());
        assertTrue(response.roles().contains("STUDENT"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User savedUser = captor.getValue();
        assertEquals("encoded-password", savedUser.getPasswordHash());
        assertEquals(Set.of(Role.STUDENT), savedUser.getRoles());

        verify(passwordEncoder).encode("Password123!");
    }

    @Test
    void registerShouldRejectExistingUsername() {
        RegisterRequest request = new RegisterRequest(
                "student1",
                "student1@example.com",
                "Password123!"
        );

        when(userRepository.existsByUsername("student1")).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerShouldRejectExistingEmail() {
        RegisterRequest request = new RegisterRequest(
                "student1",
                "student1@example.com",
                "Password123!"
        );

        when(userRepository.existsByUsername("student1")).thenReturn(false);
        when(userRepository.existsByEmail("student1@example.com")).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginShouldReturnJwtForValidCredentials() {
        UUID userId = UUID.randomUUID();

        User user = new User(
                "student1",
                "student1@example.com",
                "encoded-password",
                Set.of(Role.STUDENT)
        );
        user.setId(userId);

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123!", "encoded-password")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("test-jwt-token");

        AuthResponse response = authService.login(
                new LoginRequest("student1", "Password123!")
        );

        assertEquals("test-jwt-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(900, response.expiresIn());
        assertEquals(userId, response.userId());
        assertEquals("student1", response.username());
        assertTrue(response.roles().contains("STUDENT"));

        verify(jwtService).generateToken(user);
    }

    @Test
    void loginShouldRejectUnknownUsername() {
        when(userRepository.findByUsername("unknown"))
                .thenReturn(Optional.empty());

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(
                        new LoginRequest("unknown", "Password123!")
                )
        );

        verify(jwtService, never()).generateToken(any(User.class));
    }

    @Test
    void loginShouldRejectWrongPassword() {
        User user = new User(
                "student1",
                "student1@example.com",
                "encoded-password",
                Set.of(Role.STUDENT)
        );

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPassword!", "encoded-password"))
                .thenReturn(false);

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(
                        new LoginRequest("student1", "WrongPassword!")
                )
        );

        verify(jwtService, never()).generateToken(any(User.class));
    }
}
