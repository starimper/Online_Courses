
package kz.kbtu.onlinecourses.identity.service;

import kz.kbtu.onlinecourses.identity.dto.UpdateRolesRequest;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import kz.kbtu.onlinecourses.identity.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    private User user;
    private UUID userId;
    private Instant createdAt;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        createdAt = Instant.now();

        user = new User(
                "teststudent",
                "teststudent@example.com",
                "encoded-password",
                Set.of(Role.STUDENT)
        );

        user.setId(userId);
        user.setCreatedAt(createdAt);
    }

    @Test
    void getUserByIdShouldReturnUser() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        UserResponse response = userService.getUserById(userId);

        assertEquals(userId, response.id());
        assertEquals("teststudent", response.username());
        assertEquals("teststudent@example.com", response.email());
        assertEquals(Set.of("STUDENT"), response.roles());
        assertEquals(createdAt, response.createdAt());

        verify(userRepository).findById(userId);
    }

    @Test
    void getUserByIdShouldThrowWhenUserDoesNotExist() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> userService.getUserById(userId)
        );
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void getAllUsersShouldReturnAllUsers() {
        when(userRepository.findAll())
                .thenReturn(List.of(user));

        List<UserResponse> responses = userService.getAllUsers();

        assertEquals(1, responses.size());
        assertEquals(userId, responses.get(0).id());
        assertEquals(Set.of("STUDENT"), responses.get(0).roles());

        verify(userRepository).findAll();
    }

    @Test
    void updateUserRolesShouldSaveNewRoles() {
        Set<Role> newRoles = Set.of(Role.TEACHER, Role.ADMIN);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.updateUserRoles(
                userId,
                new UpdateRolesRequest(newRoles)
        );

        assertEquals(
                Set.of("TEACHER", "ADMIN"),
                response.roles()
        );

        verify(userRepository).save(user);
    }

    @Test
    void updateUserRolesShouldThrowWhenUserDoesNotExist() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> userService.updateUserRoles(
                        userId,
                        new UpdateRolesRequest(Set.of(Role.TEACHER))
                )
        );
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(userRepository, never()).save(any(User.class));
    }
}
