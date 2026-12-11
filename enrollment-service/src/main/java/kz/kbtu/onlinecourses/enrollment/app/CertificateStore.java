package kz.kbtu.onlinecourses.enrollment.app;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CertificateStore {
    Optional<CertificateRecord> findCertificateByEnrollmentId(UUID enrollmentId);
    List<CertificateRecord> findByStudentId(UUID studentId);
    CertificateRecord save(CertificateRecord certificate);
}
