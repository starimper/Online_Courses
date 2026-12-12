package kz.kbtu.onlinecourses.identity.config;

import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import kz.kbtu.onlinecourses.identity.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class DemoUserSeederTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);

    @Test
    void createsTheFourLocalAccountsWithHashedPasswordsAndExpectedRoles() {
        when(passwords.encode(anyString())).thenAnswer(invocation -> "bcrypt:" + invocation.getArgument(0));
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        DemoUserSeeder seeder = new DemoUserSeeder(users, passwords,
                "admin-pass", "teacher-pass", "student-one-pass", "student-two-pass");

        seeder.run(new DefaultApplicationArguments(new String[0]));

        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users, times(4)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(User::getUsername)
                .containsExactly("demo-admin", "demo-teacher", "demo-student-1", "demo-student-2");
        assertThat(captor.getAllValues()).extracting(user -> user.getRoles().iterator().next())
                .containsExactly(Role.ADMIN, Role.TEACHER, Role.STUDENT, Role.STUDENT);
        assertThat(captor.getAllValues()).extracting(User::getPasswordHash)
                .allMatch(password -> password.startsWith("bcrypt:"));
    }

    @Test
    void doesNotReplaceExistingAccountsOrPasswordsOnRestart() {
        when(users.findByUsername(anyString())).thenReturn(java.util.Optional.of(
                new User("demo", "demo@example.test", "existing-hash", Set.of(Role.STUDENT))));
        DemoUserSeeder seeder = new DemoUserSeeder(users, passwords,
                "admin-pass", "teacher-pass", "student-one-pass", "student-two-pass");

        seeder.run(new DefaultApplicationArguments(new String[0]));

        verify(users, never()).save(any());
        verifyNoInteractions(passwords);
    }
}
