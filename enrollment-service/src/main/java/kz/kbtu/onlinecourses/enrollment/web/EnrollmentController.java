package kz.kbtu.onlinecourses.enrollment.web;

import kz.kbtu.onlinecourses.enrollment.app.Actor;
import kz.kbtu.onlinecourses.enrollment.app.CertificateRecord;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentApplicationService;
import kz.kbtu.onlinecourses.enrollment.app.LearningApplicationService;
import kz.kbtu.onlinecourses.enrollment.app.LessonProgressRecord;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentHistoryEntry;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static kz.kbtu.onlinecourses.enrollment.web.EnrollmentResponses.*;

@RestController
@Validated
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {
    private static final Set<String> SORT_FIELDS = Set.of("id", "createdAt", "status", "price", "courseTitle", "courseId");
    private final EnrollmentApplicationService service;
    private final LearningApplicationService learning;

    public EnrollmentController(EnrollmentApplicationService service, LearningApplicationService learning) {
        this.service = service;
        this.learning = learning;
    }

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<EnrollmentView> create(@Valid @RequestBody EnrollmentRequests.Create request,
                                                  Authentication authentication) {
        Enrollment enrollment = service.request(Actor.from(authentication), request.courseId(), request.paymentMethod());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(enrollment.id()).toUri();
        return ResponseEntity.created(location).body(EnrollmentView.from(enrollment));
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasRole('STUDENT')")
    public EnrollmentView pay(@PathVariable UUID id, @Valid @RequestBody EnrollmentRequests.Pay request,
                              Authentication authentication) {
        return EnrollmentView.from(service.pay(Actor.from(authentication), id, request.paymentMethod()));
    }

    @GetMapping("/certificates")
    @PreAuthorize("hasRole('STUDENT')")
    public List<CertificateRecord> certificates(Authentication authentication) {
        return learning.certificates(Actor.from(authentication));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public EnrollmentView get(@PathVariable UUID id, Authentication authentication) {
        return EnrollmentView.from(service.get(Actor.from(authentication), id));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public PageView<EnrollmentView> mine(Authentication authentication, @RequestParam(defaultValue = "0") @Min(0) int page,
                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                                         @RequestParam(defaultValue = "createdAt,desc") String sort) {
        Page<Enrollment> result = service.mine(Actor.from(authentication), pageable(page, size, sort));
        return pageView(result);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public PageView<EnrollmentView> search(Authentication authentication,
            @RequestParam(required = false) UUID courseId,
            @RequestParam(required = false) UUID studentId,
            @RequestParam(required = false) EnrollmentStatus status,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        Page<Enrollment> result = service.search(Actor.from(authentication), courseId, studentId, status, from, to,
                pageable(page, size, sort));
        return pageView(result);
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public List<HistoryEntry> history(@PathVariable UUID id, Authentication authentication) {
        return service.history(Actor.from(authentication), id).stream().map(HistoryEntry::from).toList();
    }

    @GetMapping("/{id}/progress")
    @PreAuthorize("hasRole('STUDENT')")
    public List<LessonProgressRecord> progress(@PathVariable UUID id, Authentication authentication) {
        return learning.progress(Actor.from(authentication), id);
    }

    @PostMapping("/{id}/progress/{lessonId}/complete")
    @PreAuthorize("hasRole('STUDENT')")
    public LessonProgressRecord completeLesson(@PathVariable UUID id, @PathVariable UUID lessonId,
                                                Authentication authentication) {
        return learning.completeLesson(Actor.from(authentication), id, lessonId);
    }

    @PostMapping("/{id}/certificate")
    @PreAuthorize("hasRole('STUDENT')")
    public CertificateRecord issueCertificate(@PathVariable UUID id, Authentication authentication) {
        return learning.issueCertificate(Actor.from(authentication), id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> cancel(@PathVariable UUID id, Authentication authentication) {
        service.cancelByStudent(Actor.from(authentication), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<Void> complete(@PathVariable UUID id, Authentication authentication) {
        service.complete(Actor.from(authentication), id);
        return ResponseEntity.noContent().build();
    }

    private Pageable pageable(int page, int size, String sortText) {
        String[] parts = sortText.split(",", -1);
        if (parts.length != 2 || !SORT_FIELDS.contains(parts[0])
                || !(parts[1].equalsIgnoreCase("asc") || parts[1].equalsIgnoreCase("desc"))) {
            throw new IllegalArgumentException("sort must be an allowed field followed by asc or desc");
        }
        Sort sort = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
        return PageRequest.of(page, size, sort);
    }

    private PageView<EnrollmentView> pageView(Page<Enrollment> result) {
        return new PageView<>(result.getContent().stream().map(EnrollmentView::from).toList(), result.getNumber(),
                result.getSize(), result.getTotalElements(), result.getTotalPages());
    }
}
