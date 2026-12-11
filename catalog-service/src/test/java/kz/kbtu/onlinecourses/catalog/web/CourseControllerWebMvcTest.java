package kz.kbtu.onlinecourses.catalog.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.catalog.app.CatalogService;
import kz.kbtu.onlinecourses.catalog.domain.Capacity;
import kz.kbtu.onlinecourses.catalog.domain.CatalogAccessDeniedException;
import kz.kbtu.onlinecourses.catalog.domain.CatalogConflictException;
import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import kz.kbtu.onlinecourses.catalog.domain.Money;
import kz.kbtu.onlinecourses.catalog.web.dto.CreateCourseRequest;
import kz.kbtu.onlinecourses.catalog.web.dto.UpdateCourseRequest;
import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CourseController.class)
@Import({CatalogApiMapper.class, CatalogExceptionHandler.class, ApiExceptionHandler.class,
        CourseControllerWebMvcTest.TestSecurityConfig.class})
class CourseControllerWebMvcTest {

    private static final String TEACHER_ID = "22222222-2222-2222-2222-222222222201";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CatalogService catalogService;

    @TestConfiguration
    @EnableMethodSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain testFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers(HttpMethod.GET, "/api/v1/courses", "/api/v1/courses/{id}",
                                    "/api/v1/courses/{id}/lessons").permitAll()
                            .anyRequest().authenticated())
                    .httpBasic(basic -> {})
                    .build();
        }
    }

    @Test
    void searchPublishedCoursesIsPublic() throws Exception {
        CourseSummary summary = new CourseSummary(
                UUID.randomUUID(), UUID.fromString(TEACHER_ID), "Spring Boot", "Desc",
                new BigDecimal("49.99"), "KZT", 30, 2, 28, CourseStatus.PUBLISHED, 3L, Instant.now()
        );
        when(catalogService.searchPublishedCourses(any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Spring Boot"))
                .andExpect(jsonPath("$.items[0].freeSeats").value(28))
                .andExpect(jsonPath("$.items[0].lessonCount").value(3));
    }

    @Test
    void createCourseWithoutAuthReturns401() throws Exception {
        CreateCourseRequest request = new CreateCourseRequest("Title", "Desc", new BigDecimal("10.00"), "KZT", 10);

        mockMvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = TEACHER_ID, roles = "STUDENT")
    void createCourseAsStudentReturns403() throws Exception {
        CreateCourseRequest request = new CreateCourseRequest("Title", "Desc", new BigDecimal("10.00"), "KZT", 10);

        mockMvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithMockUser(username = TEACHER_ID, roles = "ADMIN")
    void createCourseAsAdminReturns403() throws Exception {
        CreateCourseRequest request = new CreateCourseRequest("Title", "Desc", new BigDecimal("10.00"), "KZT", 10);

        mockMvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = TEACHER_ID, roles = "TEACHER")
    void createCourseAsTeacherReturns201WithLocation() throws Exception {
        Course course = Course.createDraft(
                UUID.fromString(TEACHER_ID), "New Course", "Desc",
                Money.kzt(new BigDecimal("19.99")), new Capacity(15)
        );
        when(catalogService.createCourse(eq(UUID.fromString(TEACHER_ID)), any(), any(), any(), any(), anyInt()))
                .thenReturn(course);

        CreateCourseRequest request = new CreateCourseRequest("New Course", "Desc", new BigDecimal("19.99"), "KZT", 15);

        mockMvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/courses/" + course.id()))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    @WithMockUser(username = TEACHER_ID, roles = "TEACHER")
    void createCourseWithInvalidBodyReturns400ProblemDetail() throws Exception {
        CreateCourseRequest invalid = new CreateCourseRequest("", "Desc", new BigDecimal("-5.00"), "KZT", 0);

        mockMvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    @WithMockUser(username = TEACHER_ID, roles = "TEACHER")
    void publishCourseReturns204Or409OnConflict() throws Exception {
        UUID courseId = UUID.randomUUID();
        doNothing().when(catalogService).publishCourse(courseId, UUID.fromString(TEACHER_ID));

        mockMvc.perform(post("/api/v1/courses/{id}/publish", courseId))
                .andExpect(status().isNoContent());

        doThrow(new CatalogConflictException("No lessons"))
                .when(catalogService).publishCourse(courseId, UUID.fromString(TEACHER_ID));

        mockMvc.perform(post("/api/v1/courses/{id}/publish", courseId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_CONFLICT"));
    }

    @Test
    @WithMockUser(username = TEACHER_ID, roles = "TEACHER")
    void updateAnotherTeachersCourseReturns403() throws Exception {
        UUID courseId = UUID.randomUUID();
        when(catalogService.updateCourse(eq(courseId), eq(UUID.fromString(TEACHER_ID)),
                any(), any(), any(), any(), anyInt()))
                .thenThrow(new CatalogAccessDeniedException("Only owner"));

        UpdateCourseRequest request = new UpdateCourseRequest("Edited", "Desc", new BigDecimal("20.00"), "KZT", 10);

        mockMvc.perform(put("/api/v1/courses/{id}", courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CATALOG_FORBIDDEN"));
    }
}
