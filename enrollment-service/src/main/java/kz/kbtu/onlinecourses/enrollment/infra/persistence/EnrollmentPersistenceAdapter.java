package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import kz.kbtu.onlinecourses.enrollment.app.EnrollmentFilter;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentStore;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentHistoryEntry;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

@Repository
@Transactional
public class EnrollmentPersistenceAdapter implements EnrollmentStore {
    private final SpringEnrollmentJpaRepository repository;

    public EnrollmentPersistenceAdapter(SpringEnrollmentJpaRepository repository) { this.repository = repository; }

    @Override
    public Enrollment save(Enrollment enrollment) {
        EnrollmentJpaEntity entity = repository.findWithHistoryById(enrollment.id()).orElseGet(EnrollmentJpaEntity::new);
        entity.setId(enrollment.id());
        entity.setStudentId(enrollment.studentId());
        entity.setCourseId(enrollment.courseId());
        entity.setCourseTitle(enrollment.courseTitle());
        entity.setTeacherId(enrollment.teacherId());
        entity.setCreatedAt(enrollment.createdAt());
        entity.setPrice(enrollment.price());
        entity.setCurrency(enrollment.currency());
        entity.setPaymentMethod(enrollment.paymentMethod());
        entity.setStatus(enrollment.status());
        entity.setCancellationReason(enrollment.cancellationReason());
        java.util.Set<UUID> knownHistory = entity.getHistory().stream().map(EnrollmentHistoryJpaEntity::getId)
                .collect(java.util.stream.Collectors.toSet());
        for (EnrollmentHistoryEntry event : enrollment.history()) {
            if (knownHistory.contains(event.id())) continue;
            EnrollmentHistoryJpaEntity history = new EnrollmentHistoryJpaEntity();
            history.setId(event.id());
            history.setEnrollment(entity);
            history.setStatus(event.status());
            history.setCancellationReason(event.reason());
            history.setOccurredAt(event.occurredAt());
            history.setSource(event.source());
            entity.getHistory().add(history);
        }
        return toDomain(repository.saveAndFlush(entity), true);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Enrollment> findById(UUID id) {
        return repository.findWithHistoryById(id).map(entity -> toDomain(entity, true));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enrollment> search(EnrollmentFilter filter, Pageable pageable) {
        return repository.findAll(specification(filter), pageable).map(entity -> toDomain(entity, false));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enrollment> findStalePending(Instant requestedAtOrBefore) {
        return repository.findStalePending(requestedAtOrBefore).stream().map(entity -> toDomain(entity, true)).toList();
    }

    private Specification<EnrollmentJpaEntity> specification(EnrollmentFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.studentId() != null) predicates.add(cb.equal(root.get("studentId"), filter.studentId()));
            if (filter.teacherId() != null) predicates.add(cb.equal(root.get("teacherId"), filter.teacherId()));
            if (filter.courseId() != null) predicates.add(cb.equal(root.get("courseId"), filter.courseId()));
            if (filter.status() != null) predicates.add(cb.equal(root.get("status"), filter.status()));
            if (filter.from() != null || filter.to() != null) {
                var history = query.subquery(Integer.class);
                var h = history.from(EnrollmentHistoryJpaEntity.class);
                history.select(cb.literal(1)).where(cb.equal(h.get("enrollment").get("id"), root.get("id")),
                        cb.equal(h.get("source"), "REQUESTED"),
                        filter.from() == null ? cb.conjunction() : cb.greaterThanOrEqualTo(h.<java.time.Instant>get("occurredAt"), filter.from()),
                        filter.to() == null ? cb.conjunction() : cb.lessThan(h.<java.time.Instant>get("occurredAt"), filter.to()));
                predicates.add(cb.exists(history));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Enrollment toDomain(EnrollmentJpaEntity entity, boolean includeHistory) {
        List<EnrollmentHistoryEntry> events = includeHistory ? entity.getHistory().stream()
                .map(e -> new EnrollmentHistoryEntry(e.getId(), e.getStatus(), e.getCancellationReason(), e.getOccurredAt(), e.getSource()))
                .toList() : List.of();
        return Enrollment.restore(entity.getId(), entity.getStudentId(), entity.getCourseId(), entity.getCourseTitle(),
                entity.getTeacherId(), entity.getPrice(), entity.getCurrency(), entity.getPaymentMethod(), entity.getStatus(),
                entity.getCancellationReason(), entity.getCreatedAt(), entity.getVersion() == null ? 0 : entity.getVersion(), events);
    }
}
