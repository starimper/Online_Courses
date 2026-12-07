package kz.kbtu.onlinecourses.enrollment.app;

import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.util.List;

public interface EnrollmentStore {
    Enrollment save(Enrollment enrollment);
    Optional<Enrollment> findById(UUID id);
    Page<Enrollment> search(EnrollmentFilter filter, Pageable pageable);
    List<Enrollment> findStalePending(Instant requestedAtOrBefore);
}
