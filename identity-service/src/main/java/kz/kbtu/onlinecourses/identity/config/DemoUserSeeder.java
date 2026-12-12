package kz.kbtu.onlinecourses.identity.config;

import kz.kbtu.onlinecourses.identity.entity.Role;
import kz.kbtu.onlinecourses.identity.entity.User;
import kz.kbtu.onlinecourses.identity.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Component
@Profile("docker")
public class DemoUserSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String adminPassword;
    private final String teacherPassword;
    private final String studentOnePassword;
    private final String studentTwoPassword;

    public DemoUserSeeder(
            UserRepository users,
            PasswordEncoder passwords,
            @Value("${DEMO_ADMIN_PASSWORD}") String adminPassword,
            @Value("${DEMO_TEACHER_PASSWORD}") String teacherPassword,
            @Value("${DEMO_STUDENT_ONE_PASSWORD}") String studentOnePassword,
            @Value("${DEMO_STUDENT_TWO_PASSWORD}") String studentTwoPassword) {
        this.users = users;
        this.passwords = passwords;
        this.adminPassword = adminPassword;
        this.teacherPassword = teacherPassword;
        this.studentOnePassword = studentOnePassword;
        this.studentTwoPassword = studentTwoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createIfMissing("demo-admin", "demo-admin@example.test", adminPassword, Role.ADMIN);
        createIfMissing("demo-teacher", "demo-teacher@example.test", teacherPassword, Role.TEACHER);
        createIfMissing("demo-student-1", "demo-student-1@example.test", studentOnePassword, Role.STUDENT);
        createIfMissing("demo-student-2", "demo-student-2@example.test", studentTwoPassword, Role.STUDENT);
    }

    private void createIfMissing(String username, String email, String rawPassword, Role role) {
        if (users.findByUsername(username).isPresent()) {
            return;
        }
        if (rawPassword == null || rawPassword.length() < 8 || rawPassword.length() > 72) {
            throw new IllegalStateException("Demo password for " + username + " must contain 8 to 72 characters");
        }
        if (users.existsByEmail(email)) {
            throw new IllegalStateException("Demo email is already assigned to another account: " + email);
        }
        users.save(new User(username, email, passwords.encode(rawPassword), Set.of(role)));
    }
}
