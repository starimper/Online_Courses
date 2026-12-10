package kz.kbtu.onlinecourses.payment.infra.persistence;

import jakarta.persistence.criteria.Predicate;
import kz.kbtu.onlinecourses.payment.domain.PaymentFilter;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class PaymentSpecifications {

    private PaymentSpecifications() { }

    static Specification<PaymentEntity> matches(PaymentFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (f.status() != null) where.add(cb.equal(root.get("status"), f.status()));
            if (f.studentId() != null) where.add(cb.equal(root.get("studentId"), f.studentId()));
            if (f.enrollmentId() != null) where.add(cb.equal(root.get("enrollmentId"), f.enrollmentId()));
            if (f.from() != null) where.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), f.from()));
            if (f.to() != null) where.add(cb.lessThan(root.<Instant>get("createdAt"), f.to()));
            return cb.and(where.toArray(new Predicate[0]));
        };
    }
}