package kz.kbtu.onlinecourses.catalog.web;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.catalog.app.CatalogService;
import kz.kbtu.onlinecourses.catalog.domain.Capacity;
import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseRepository;
import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;
import kz.kbtu.onlinecourses.catalog.domain.Lesson;
import kz.kbtu.onlinecourses.catalog.domain.Money;
import kz.kbtu.onlinecourses.catalog.infra.config.CatalogSecurityConfiguration;
import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import kz.kbtu.onlinecourses.common.web.StarterSecurityConfiguration;
import kz.kbtu.onlinecourses.common.web.security.SharedJwtSecurityAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CourseController.class)
@Import({
        CatalogApiMapper.class,
        CatalogExceptionHandler.class,
        ApiExceptionHandler.class,
        CatalogSecurityConfiguration.class,
        CatalogService.class
})
@ImportAutoConfiguration({
        SharedJwtSecurityAutoConfiguration.class,
        StarterSecurityConfiguration.class
})
@TestPropertySource(properties = {
        "JWT_SECRET=012345678901234567890123456789012345678901234567",
        "app.jwt.issuer=online-courses-identity",
        "app.catalog.gateway-base-url=http://localhost:8080"
})
class CatalogJwtSecurityIntegrationTest {

    private static final String SECRET = "012345678901234567890123456789012345678901234567";
    private static final String ISSUER = "online-courses-identity";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CourseRepository courseRepository;

    @Test
    void publicCourseSearchAcceptsAnonymousAndValidRoleTokens() throws Exception {
        when(courseRepository.searchPublished(any(), any(), any(), any())).thenReturn(Page.empty());

        mvc.perform(get("/api/v1/courses"))
                .andExpect(status().isOk());

        for (String role : List.of("STUDENT", "TEACHER", "ADMIN")) {
            mvc.perform(get("/api/v1/courses")
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                    SECRET, ISSUER, UUID.randomUUID(), List.of(role),
                                    Instant.now().plusSeconds(300), Instant.now())))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void publicCourseAndLessonReadsRemainAnonymous() throws Exception {
        UUID courseId = UUID.randomUUID();
        Course course = publishedCourse(courseId, UUID.randomUUID());
        when(courseRepository.findPublishedById(courseId)).thenReturn(Optional.of(course));
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(courseRepository.findLessonsByCourseId(courseId)).thenReturn(List.of());

        mvc.perform(get("/api/v1/courses/{id}", courseId))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/courses/{id}/lessons", courseId))
                .andExpect(status().isOk());
    }

    @Test
    void teacherJwtCanAccessTeacherCourseList() throws Exception {
        when(courseRepository.findByTeacherId(any(UUID.class), any())).thenReturn(Page.empty());

        mvc.perform(get("/api/v1/courses/mine")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isOk());
    }

    @Test
    void nonTeacherJwtCannotAccessTeacherCourseList() throws Exception {
        for (String role : List.of("STUDENT", "ADMIN")) {
            mvc.perform(get("/api/v1/courses/mine")
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                    SECRET, ISSUER, UUID.randomUUID(), List.of(role),
                                    Instant.now().plusSeconds(300), Instant.now())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void protectedWriteWithoutAuthorizationGetsUnauthorized() throws Exception {
        mvc.perform(post("/api/v1/courses"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allWriteRoutesRequireAuthentication() throws Exception {
        UUID courseId = UUID.randomUUID();
        mvc.perform(put("/api/v1/courses/{id}", courseId))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/courses/{id}/publish", courseId))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/courses/{id}/lessons", courseId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentJwtCannotPerformTeacherOnlyWrites() throws Exception {
        String authorization = bearerToken(
                SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"),
                Instant.now().plusSeconds(300), Instant.now());
        String courseBody = "{\"title\":\"Title\",\"description\":\"Description\","
                + "\"price\":10.00,\"currency\":\"KZT\",\"capacity\":10}";
        String lessonBody = "{\"title\":\"Lesson\",\"content\":\"Lesson content\","
                + "\"position\":1,\"durationMinutes\":30}";

        mvc.perform(post("/api/v1/courses")
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType("application/json")
                        .content(courseBody))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/courses/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType("application/json")
                        .content(courseBody))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/courses/{id}/publish", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/courses/{id}/lessons", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType("application/json")
                        .content(lessonBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidJwtVariantsGetUnauthorized() throws Exception {
        Instant now = Instant.now();
        List<String> invalidTokens = List.of(
                "Bearer not-a-jwt",
                bearerToken("different-test-secret-that-is-at-least-32-bytes-long", ISSUER,
                        UUID.randomUUID(), List.of("TEACHER"), now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                        now.minusSeconds(120), now.minusSeconds(300)),
                bearerToken(SECRET, "wrong-issuer", UUID.randomUUID(), List.of("TEACHER"),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"), null, now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                        now.plusSeconds(300), null),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of(),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER", 17),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, null, List.of("TEACHER"),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, " ", List.of("TEACHER"),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, "not-a-uuid", List.of("TEACHER"),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, UUID.randomUUID(), List.of("SUPERUSER"),
                        now.plusSeconds(300), now)
        );

        for (String token : invalidTokens) {
            mvc.perform(get("/api/v1/courses/mine")
                            .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void courseOwnerCanUpdateCourseWithJwtSubject() throws Exception {
        UUID courseId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        Course course = draftCourse(courseId, ownerId);
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(put("/api/v1/courses/{id}", courseId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, ownerId, List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType("application/json")
                        .content("{\"title\":\"Updated\",\"description\":\"Description\","
                                + "\"price\":20.00,\"currency\":\"KZT\",\"capacity\":10}"))
                .andExpect(status().isOk());
    }

    @Test
    void teacherCannotUpdateAnotherTeachersCourse() throws Exception {
        UUID courseId = UUID.randomUUID();
        Course course = draftCourse(courseId, UUID.randomUUID());
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));

        mvc.perform(put("/api/v1/courses/{id}", courseId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType("application/json")
                        .content("{\"title\":\"Updated\",\"description\":\"Description\","
                                + "\"price\":20.00,\"currency\":\"KZT\",\"capacity\":10}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void courseOwnerCanPublishCourseWithJwtSubject() throws Exception {
        UUID courseId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        Course course = draftCourse(courseId, ownerId);
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(courseRepository.countLessonsByCourseId(courseId)).thenReturn(1L);
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post("/api/v1/courses/{id}/publish", courseId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, ownerId, List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isNoContent());
    }

    @Test
    void teacherCannotPublishAnotherTeachersCourse() throws Exception {
        UUID courseId = UUID.randomUUID();
        when(courseRepository.findById(courseId))
                .thenReturn(Optional.of(draftCourse(courseId, UUID.randomUUID())));

        mvc.perform(post("/api/v1/courses/{id}/publish", courseId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    void courseOwnerCanAddLessonWithJwtSubject() throws Exception {
        UUID courseId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        when(courseRepository.findById(courseId))
                .thenReturn(Optional.of(draftCourse(courseId, ownerId)));
        when(courseRepository.saveLesson(any(Lesson.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post("/api/v1/courses/{id}/lessons", courseId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, ownerId, List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType("application/json")
                        .content("{\"title\":\"Lesson\",\"content\":\"Lesson content\","
                                + "\"position\":1,\"durationMinutes\":30}"))
                .andExpect(status().isCreated());
    }

    @Test
    void teacherCannotAddLessonToAnotherTeachersCourse() throws Exception {
        UUID courseId = UUID.randomUUID();
        when(courseRepository.findById(courseId))
                .thenReturn(Optional.of(draftCourse(courseId, UUID.randomUUID())));

        mvc.perform(post("/api/v1/courses/{id}/lessons", courseId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType("application/json")
                        .content("{\"title\":\"Lesson\",\"content\":\"Lesson content\","
                                + "\"position\":1,\"durationMinutes\":30}"))
                .andExpect(status().isForbidden());
    }

    private Course draftCourse(UUID courseId, UUID teacherId) {
        return new Course(courseId, teacherId, "Test Course", "Description",
                Money.kzt(new BigDecimal("10.00")), new Capacity(10), 0,
                CourseStatus.DRAFT, Instant.now(), Instant.now());
    }

    private Course publishedCourse(UUID courseId, UUID teacherId) {
        return new Course(courseId, teacherId, "Test Course", "Description",
                Money.kzt(new BigDecimal("10.00")), new Capacity(10), 0,
                CourseStatus.PUBLISHED, Instant.now(), Instant.now());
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
