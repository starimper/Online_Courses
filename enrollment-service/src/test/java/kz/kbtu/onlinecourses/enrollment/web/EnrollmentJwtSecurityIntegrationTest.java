package kz.kbtu.onlinecourses.enrollment.web;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.common.web.StarterSecurityConfiguration;
import kz.kbtu.onlinecourses.common.web.security.SharedJwtSecurityAutoConfiguration;
import kz.kbtu.onlinecourses.enrollment.app.CatalogCoursePort;
import kz.kbtu.onlinecourses.enrollment.app.CatalogCourseSnapshot;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentStore;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentApplicationService;
import kz.kbtu.onlinecourses.enrollment.app.LearningApplicationService;
import kz.kbtu.onlinecourses.enrollment.app.ProcessedEventStore;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EnrollmentController.class)
@Import({
        EnrollmentSecurityConfiguration.class,
        EnrollmentExceptionHandler.class,
        EnrollmentApplicationService.class,
        EnrollmentJwtSecurityIntegrationTest.TestMetrics.class
})
@ImportAutoConfiguration({
        SharedJwtSecurityAutoConfiguration.class,
        StarterSecurityConfiguration.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=012345678901234567890123456789012345678901234567",
        "app.jwt.issuer=online-courses-identity"
})
class EnrollmentJwtSecurityIntegrationTest {

    @TestConfiguration
    static class TestMetrics {
        @Bean
        @Primary
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    private static final String SECRET = "012345678901234567890123456789012345678901234567";
    private static final String ISSUER = "online-courses-identity";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EnrollmentStore store;

    @MockitoBean
    private CatalogCoursePort catalog;

    @MockitoBean
    private ProcessedEventStore processedEvents;

    @MockitoBean
    private LearningApplicationService learning;

    @Test
    void studentJwtCanCreateEnrollment() throws Exception {
        UUID studentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(catalog.getPublishedCourse(courseId)).thenReturn(new CatalogCourseSnapshot(
                courseId, UUID.randomUUID(), "Java", new BigDecimal("100.00"), "KZT"));
        when(store.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post("/api/v1/enrollments")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, studentId, List.of("STUDENT"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType("application/json")
                        .content("{\"courseId\":\"" + courseId + "\",\"paymentMethod\":\"pm_test_ok\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void teacherAndAdminJwtCanSearchEnrollments() throws Exception {
        when(store.search(any(), any(Pageable.class))).thenReturn(Page.empty());

        for (String role : List.of("TEACHER", "ADMIN")) {
            mvc.perform(get("/api/v1/enrollments")
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                    SECRET, ISSUER, UUID.randomUUID(), List.of(role),
                                    Instant.now().plusSeconds(300), Instant.now())))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void studentCannotReadAnotherStudentsEnrollment() throws Exception {
        UUID ownerId = UUID.randomUUID();
        Enrollment enrollment = Enrollment.request(ownerId, UUID.randomUUID(), "Java", UUID.randomUUID(),
                    new BigDecimal("100.00"), "KZT", "pm_test_ok", Instant.now());
        when(store.findById(enrollment.id())).thenReturn(Optional.of(enrollment));

        mvc.perform(get("/api/v1/enrollments/{id}", enrollment.id())
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                    SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"),
                                    Instant.now().plusSeconds(300), Instant.now())))
                    .andExpect(status().isForbidden());
    }

    @Test
    void enrollmentTeacherCanReadEnrollment() throws Exception {
        UUID teacherId = UUID.randomUUID();
        Enrollment enrollment = Enrollment.request(UUID.randomUUID(), UUID.randomUUID(), "Java", teacherId,
                    new BigDecimal("100.00"), "KZT", "pm_test_ok", Instant.now());
        when(store.findById(enrollment.id())).thenReturn(Optional.of(enrollment));

        mvc.perform(get("/api/v1/enrollments/{id}", enrollment.id())
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                    SECRET, ISSUER, teacherId, List.of("TEACHER"),
                                    Instant.now().plusSeconds(300), Instant.now())))
                    .andExpect(status().isOk());
    }

    @Test
    void insufficientRoleGetsForbidden() throws Exception {
        mvc.perform(post("/api/v1/enrollments")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType("application/json")
                        .content("{\"courseId\":\"" + UUID.randomUUID()
                                + "\",\"paymentMethod\":\"pm_test_ok\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherCannotCancelEnrollment() throws Exception {
        mvc.perform(post("/api/v1/enrollments/{id}/cancel", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCannotCompleteEnrollment() throws Exception {
        mvc.perform(post("/api/v1/enrollments/{id}/complete", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingAuthorizationGetsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/enrollments/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidJwtVariantsGetUnauthorized() throws Exception {
        Instant now = Instant.now();
        List<String> invalidTokens = List.of(
                "Bearer not-a-jwt",
                bearerToken("different-test-secret-that-is-at-least-32-bytes-long", ISSUER,
                        UUID.randomUUID(), List.of("STUDENT"), now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"),
                        now.minusSeconds(120), now.minusSeconds(300)),
                bearerToken(SECRET, "wrong-issuer", UUID.randomUUID(), List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"), null, now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"),
                        now.plusSeconds(300), null),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of(),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT", 17),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, null, List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, " ", List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, "not-a-uuid", List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("SUPERUSER"),
                        now.plusSeconds(300), now)
        );

        for (String token : invalidTokens) {
            mvc.perform(get("/api/v1/enrollments/my")
                            .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isUnauthorized());
        }
    }

    private String bearerToken(
            String secret,
            String issuer,
            UUID subject,
            List<?> roles,
            Instant expiresAt,
            Instant issuedAt
    ) throws Exception {
        return bearerTokenWithSubject(secret, issuer, subject.toString(), roles, expiresAt, issuedAt);
    }

    private String bearerTokenWithSubject(
            String secret,
            String issuer,
            String subject,
            List<?> roles,
            Instant expiresAt,
            Instant issuedAt
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .claim("username", "integration-test")
                .claim("roles", roles);
        if (subject != null) {
            claims.subject(subject);
        }
        if (expiresAt != null) {
            claims.expirationTime(Date.from(expiresAt));
        }
        if (issuedAt != null) {
            claims.issueTime(Date.from(issuedAt));
        }

        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return "Bearer " + jwt.serialize();
    }
}

