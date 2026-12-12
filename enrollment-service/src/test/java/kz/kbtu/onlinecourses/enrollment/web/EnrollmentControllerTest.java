package kz.kbtu.onlinecourses.enrollment.web;

import kz.kbtu.onlinecourses.enrollment.app.Actor;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentApplicationService;
import kz.kbtu.onlinecourses.enrollment.app.LearningApplicationService;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EnrollmentController.class)
@Import({EnrollmentExceptionHandler.class, EnrollmentControllerTest.TestSecurity.class})
class EnrollmentControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean EnrollmentApplicationService service;
    @MockitoBean LearningApplicationService learning;

    @Test
    void studentCanCreateEnrollmentAndGetsLocationHeader() throws Exception {
        UUID studentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Enrollment enrollment = Enrollment.request(studentId, courseId, "Java", UUID.randomUUID(),
                new BigDecimal("100.00"), "KZT", "pm_test_ok", java.time.Instant.now());
        when(service.request(any(Actor.class), eq(courseId), eq("pm_test_ok"))).thenReturn(enrollment);

        mvc.perform(post("/api/v1/enrollments")
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("roles", List.of("STUDENT")))
                                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT")))
                        .contentType("application/json")
                        .content("{\"courseId\":\"" + courseId + "\",\"paymentMethod\":\"pm_test_ok\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith(enrollment.id().toString())))
                .andExpect(jsonPath("$.id").value(enrollment.id().toString()))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void nonStudentCannotCreateEnrollment() throws Exception {
        mvc.perform(post("/api/v1/enrollments")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("roles", List.of("TEACHER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                        .contentType("application/json")
                        .content("{\"courseId\":\"" + UUID.randomUUID() + "\",\"paymentMethod\":\"pm_test_ok\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void invalidPageNumberReturnsProblemDetailBadRequest() throws Exception {
        mvc.perform(get("/api/v1/enrollments/my?page=-1")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("roles", List.of("STUDENT")))
                                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));

        verifyNoInteractions(service);
    }

    @TestConfiguration
    @EnableMethodSecurity
    static class TestSecurity {
        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http.csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.POST, "/api/v1/enrollments").authenticated()
                            .anyRequest().authenticated())
                    .build();
        }
    }
}
