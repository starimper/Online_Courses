package kz.kbtu.onlinecourses.catalog.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.onlinecourses.catalog.app.CatalogService;
import kz.kbtu.onlinecourses.catalog.domain.CatalogValidationException;
import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import kz.kbtu.onlinecourses.catalog.domain.Lesson;
import kz.kbtu.onlinecourses.catalog.web.dto.CourseResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.CourseSummaryResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.CreateCourseRequest;
import kz.kbtu.onlinecourses.catalog.web.dto.CreateLessonRequest;
import kz.kbtu.onlinecourses.catalog.web.dto.LessonResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.PagedResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.UpdateCourseRequest;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/courses")
@Tag(name = "Courses", description = "Course catalog, lessons, and publishing endpoints")
public class CourseController {

    private final CatalogService catalogService;
    private final CatalogApiMapper mapper;

    public CourseController(CatalogService catalogService, CatalogApiMapper mapper) {
        this.catalogService = catalogService;
        this.mapper = mapper;
    }

    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Create a DRAFT course", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<CourseResponse> createCourse(@Valid @RequestBody CreateCourseRequest request,
                                                       Authentication authentication) {
        UUID teacherId = extractUserId(authentication);
        Course created = catalogService.createCourse(
                teacherId,
                request.title(),
                request.description(),
                request.price(),
                request.currency(),
                request.capacity()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(mapper.toCourseResponse(created));
    }

    @GetMapping
    @Operation(summary = "Search published courses with pagination and filters")
    public PagedResponse<CourseSummaryResponse> searchPublished(
            @Parameter(description = "Search substring in title (e.g. Spring)")
            @RequestParam(name = "q", required = false) String query,
            @Parameter(description = "Filter by teacher UUID (e.g. 22222222-2222-2222-2222-222222222201)")
            @RequestParam(name = "teacherId", required = false) UUID teacherId,
            @Parameter(description = "Maximum course price (e.g. 50.00)")
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        Page<CourseSummary> page = catalogService.searchPublishedCourses(query, teacherId, maxPrice, pageable);
        return mapper.toPagedSummaryResponse(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a published course by ID (used by enrollment-service)")
    public CourseResponse getPublishedCourse(
            @Parameter(description = "Course UUID", example = "11111111-1111-1111-1111-111111111101")
            @PathVariable UUID id) {
        return mapper.toCourseResponse(catalogService.getPublishedCourse(id));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "List authenticated teacher's courses including drafts",
            security = @SecurityRequirement(name = "bearerAuth"))
    public PagedResponse<CourseSummaryResponse> getMyCourses(@ParameterObject @PageableDefault(size = 20) Pageable pageable,
                                                             Authentication authentication) {
        UUID teacherId = extractUserId(authentication);
        Page<CourseSummary> page = catalogService.getTeacherCourses(teacherId, pageable);
        return mapper.toPagedSummaryResponse(page);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Update own course", security = @SecurityRequirement(name = "bearerAuth"))
    public CourseResponse updateCourse(
            @Parameter(description = "Course UUID", example = "11111111-1111-1111-1111-111111111101")
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCourseRequest request,
            Authentication authentication) {
        UUID teacherId = extractUserId(authentication);
        Course updated = catalogService.updateCourse(
                id,
                teacherId,
                request.title(),
                request.description(),
                request.price(),
                request.currency(),
                request.capacity()
        );
        return mapper.toCourseResponse(updated);
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Publish own course (requires at least one lesson)",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Void> publishCourse(
            @Parameter(description = "Course UUID", example = "11111111-1111-1111-1111-111111111101")
            @PathVariable UUID id,
            Authentication authentication) {
        UUID teacherId = extractUserId(authentication);
        catalogService.publishCourse(id, teacherId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/lessons")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Add a lesson to own course", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<LessonResponse> addLesson(
            @Parameter(description = "Course UUID", example = "11111111-1111-1111-1111-111111111101")
            @PathVariable UUID id,
            @Valid @RequestBody CreateLessonRequest request,
            Authentication authentication) {
        UUID teacherId = extractUserId(authentication);
        Lesson lesson = catalogService.addLesson(
                id,
                teacherId,
                request.title(),
                request.content(),
                request.position(),
                request.durationMinutes()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{lessonId}")
                .buildAndExpand(lesson.id())
                .toUri();
        return ResponseEntity.created(location).body(mapper.toLessonResponse(lesson));
    }

    @GetMapping("/{id}/lessons")
    @Operation(summary = "Get ordered lessons for a published course")
    public List<LessonResponse> getCourseLessons(
            @Parameter(description = "Course UUID", example = "11111111-1111-1111-1111-111111111101")
            @PathVariable UUID id,
            Authentication authentication) {
        UUID optionalActorId = extractOptionalUserId(authentication);
        return catalogService.getCourseLessons(id, optionalActorId).stream()
                .map(mapper::toLessonResponse)
                .toList();
    }

    private UUID extractUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new CatalogValidationException("Authenticated subject is missing");
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            throw new CatalogValidationException("Authenticated subject must be a valid UUID");
        }
    }

    private UUID extractOptionalUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            return null;
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
