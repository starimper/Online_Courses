package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import kz.kbtu.onlinecourses.enrollment.app.CertificateRecord;
import kz.kbtu.onlinecourses.enrollment.app.CertificateStore;
import kz.kbtu.onlinecourses.enrollment.app.LessonProgressRecord;
import kz.kbtu.onlinecourses.enrollment.app.LessonProgressStore;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Repository
@Transactional
public class LearningPersistenceAdapter implements LessonProgressStore, CertificateStore {
    private final LessonProgressRepository progressRepository;
    private final CertificateRepository certificateRepository;

    public LearningPersistenceAdapter(LessonProgressRepository progressRepository, CertificateRepository certificateRepository) {
        this.progressRepository = progressRepository;
        this.certificateRepository = certificateRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LessonProgressRecord> findByEnrollmentId(UUID enrollmentId) {
        return progressRepository.findByEnrollmentIdOrderByCompletedAtAsc(enrollmentId).stream()
                .map(item -> new LessonProgressRecord(item.getEnrollmentId(), item.getLessonId(), item.getCompletedAt())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(UUID enrollmentId, UUID lessonId) {
        return progressRepository.existsByEnrollmentIdAndLessonId(enrollmentId, lessonId);
    }

    @Override
    public LessonProgressRecord save(LessonProgressRecord progress) {
        LessonProgressJpaEntity saved = progressRepository.save(new LessonProgressJpaEntity(
                UUID.randomUUID(), progress.enrollmentId(), progress.lessonId(), progress.completedAt()));
        return new LessonProgressRecord(saved.getEnrollmentId(), saved.getLessonId(), saved.getCompletedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<CertificateRecord> findCertificateByEnrollmentId(UUID enrollmentId) {
        return certificateRepository.findByEnrollmentId(enrollmentId).map(this::toCertificate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CertificateRecord> findByStudentId(UUID studentId) {
        return certificateRepository.findByStudentIdOrderByIssuedAtDesc(studentId).stream().map(this::toCertificate).toList();
    }

    @Override
    public CertificateRecord save(CertificateRecord certificate) {
        CertificateJpaEntity saved = certificateRepository.save(new CertificateJpaEntity(certificate.id(), certificate.enrollmentId(),
                certificate.studentId(), certificate.courseId(), certificate.courseTitle(), certificate.issuedAt()));
        return toCertificate(saved);
    }

    private CertificateRecord toCertificate(CertificateJpaEntity item) {
        return new CertificateRecord(item.getId(), item.getEnrollmentId(), item.getStudentId(), item.getCourseId(),
                item.getCourseTitle(), item.getIssuedAt());
    }
}
