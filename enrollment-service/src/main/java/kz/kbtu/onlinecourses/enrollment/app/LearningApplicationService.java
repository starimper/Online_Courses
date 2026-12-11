package kz.kbtu.onlinecourses.enrollment.app;

import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentErrors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
public class LearningApplicationService {
    private final EnrollmentStore enrollments;
    private final CatalogCoursePort catalog;
    private final LessonProgressStore progress;
    private final CertificateStore certificates;

    public LearningApplicationService(EnrollmentStore enrollments, CatalogCoursePort catalog,
                                      LessonProgressStore progress, CertificateStore certificates) {
        this.enrollments = enrollments;
        this.catalog = catalog;
        this.progress = progress;
        this.certificates = certificates;
    }

    @Transactional(readOnly = true)
    public List<LessonProgressRecord> progress(Actor actor, UUID enrollmentId) {
        Enrollment enrollment = studentEnrollment(actor, enrollmentId);
        return progress.findByEnrollmentId(enrollment.id());
    }

    @Transactional
    public LessonProgressRecord completeLesson(Actor actor, UUID enrollmentId, UUID lessonId) {
        Enrollment enrollment = studentEnrollment(actor, enrollmentId);
        if (enrollment.status() != EnrollmentStatus.CONFIRMED && enrollment.status() != EnrollmentStatus.COMPLETED) {
            throw new EnrollmentErrors.Conflict("Only a confirmed enrollment can access lessons");
        }
        boolean lessonExists = catalog.getPublishedLessons(enrollment.courseId()).stream()
                .anyMatch(lesson -> lesson.id().equals(lessonId));
        if (!lessonExists) throw new EnrollmentErrors.Conflict("Lesson does not belong to this course");
        if (progress.exists(enrollment.id(), lessonId)) {
            return progress.findByEnrollmentId(enrollment.id()).stream()
                    .filter(item -> item.lessonId().equals(lessonId)).findFirst().orElseThrow();
        }
        return progress.save(new LessonProgressRecord(enrollment.id(), lessonId, Instant.now()));
    }

    @Transactional
    public CertificateRecord issueCertificate(Actor actor, UUID enrollmentId) {
        Enrollment enrollment = studentEnrollment(actor, enrollmentId);
        CertificateRecord existing = certificates.findCertificateByEnrollmentId(enrollment.id()).orElse(null);
        if (existing != null) return existing;
        if (enrollment.status() != EnrollmentStatus.CONFIRMED && enrollment.status() != EnrollmentStatus.COMPLETED) {
            throw new EnrollmentErrors.Conflict("Payment must be completed before issuing a certificate");
        }
        List<CatalogLessonSnapshot> lessons = catalog.getPublishedLessons(enrollment.courseId());
        if (lessons.isEmpty()) throw new EnrollmentErrors.Conflict("This course has no lessons");
        HashSet<UUID> completed = new HashSet<>();
        progress.findByEnrollmentId(enrollment.id()).forEach(item -> completed.add(item.lessonId()));
        if (!lessons.stream().allMatch(lesson -> completed.contains(lesson.id()))) {
            throw new EnrollmentErrors.Conflict("Complete every lesson before issuing a certificate");
        }
        return certificates.save(new CertificateRecord(UUID.randomUUID(), enrollment.id(), enrollment.studentId(),
                enrollment.courseId(), enrollment.courseTitle(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<CertificateRecord> certificates(Actor actor) {
        if (!actor.has("STUDENT")) throw new EnrollmentErrors.Forbidden();
        return certificates.findByStudentId(actor.id());
    }

    private Enrollment studentEnrollment(Actor actor, UUID enrollmentId) {
        if (!actor.has("STUDENT")) throw new EnrollmentErrors.Forbidden();
        Enrollment enrollment = enrollments.findById(enrollmentId).orElseThrow(EnrollmentErrors.NotFound::new);
        if (!actor.id().equals(enrollment.studentId())) throw new EnrollmentErrors.Forbidden();
        return enrollment;
    }
}
