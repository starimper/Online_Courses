package kz.kbtu.onlinecourses.payment.infra.persistence;

import kz.kbtu.onlinecourses.payment.domain.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class PaymentPersistenceAdapter implements PaymentRepository {

    private final PaymentJpaRepository jpa;
    private final JdbcTemplate jdbcTemplate;

    public PaymentPersistenceAdapter(PaymentJpaRepository jpa, JdbcTemplate jdbcTemplate) {
        this.jpa = jpa;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void lockByEnrollmentId(UUID enrollmentId) {
        jdbcTemplate.execute("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                (PreparedStatementCallback<Void>) statement -> {
                    statement.setString(1, enrollmentId.toString());
                    statement.execute();
                    return null;
                });
    }

    @Override
    public Optional<Payment> findById(UUID id) {
        return jpa.findWithAttemptsById(id).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByEnrollmentId(UUID enrollmentId) {
        return jpa.findWithAttemptsByEnrollmentId(enrollmentId).map(this::toDomain);
    }

    @Override
    public Payment save(Payment payment) {
        PaymentEntity entity;
        if (payment.version() == null) {
            entity = new PaymentEntity(payment.id(), payment.enrollmentId(), payment.createdAt());
        } else {
            entity = jpa.findById(payment.id())
                    .orElseThrow(() -> new PaymentNotFoundException("Payment " + payment.id() + " not found"));
            if (!Objects.equals(entity.getVersion(), payment.version())) {
                throw new ObjectOptimisticLockingFailureException(PaymentEntity.class, payment.id());
            }
        }
        copyState(payment, entity);
        return toDomain(jpa.saveAndFlush(entity));
    }

    private void copyState(Payment payment, PaymentEntity entity) {
        entity.setStudentId(payment.studentId());
        entity.setAmount(payment.money() == null ? null : payment.money().amount());
        entity.setCurrency(payment.money() == null ? null : payment.money().currency());
        entity.setPaymentMethod(payment.paymentMethod());
        entity.setStatus(payment.status());
        entity.setIntentReceived(payment.isIntentReceived());
        entity.setSeatReserved(payment.isSeatReserved());
        entity.setRefundReason(payment.refundReason());

        Set<UUID> known = entity.getAttempts().stream().map(PaymentAttemptEntity::getId).collect(Collectors.toSet());

        for (PaymentAttempt a : payment.attempts()) {
            if (!known.contains(a.id())) {
                entity.addAttempt(new PaymentAttemptEntity(a.id(), a.attemptNo(), a.outcome(), a.errorCode(), a.createdAt()));
            }
        }
    }

    private Payment toDomain(PaymentEntity e) {
        Money money = e.getAmount() == null ? null : new Money(e.getAmount(), e.getCurrency());
        return Payment.restore(
                e.getId(), e.getEnrollmentId(), e.getStudentId(), money, e.getPaymentMethod(),
                e.getStatus(), e.isIntentReceived(), e.isSeatReserved(), e.getRefundReason(),
                e.getVersion(), e.getCreatedAt(),
                e.getAttempts().stream()
                        .map(a -> new PaymentAttempt(a.getId(), a.getAttemptNo(), a.getOutcome(),
                                a.getErrorCode(), a.getCreatedAt()))
                        .toList());
    }

    @Override
    public Page<Payment> findByStudentId(UUID studentId, Pageable pageable) {
        return jpa.findByStudentId(studentId, pageable).map(this::toSummary);
    }

    @Override
    public Page<Payment> search(PaymentFilter filter, Pageable pageable) {
        return jpa.findAll(PaymentSpecifications.matches(filter), pageable).map(this::toSummary);
    }

    private Payment toSummary(PaymentEntity e) {
        Money money = e.getAmount() == null ? null : new Money(e.getAmount(), e.getCurrency());
        return Payment.restore(
                e.getId(), e.getEnrollmentId(), e.getStudentId(), money, e.getPaymentMethod(),
                e.getStatus(), e.isIntentReceived(), e.isSeatReserved(), e.getRefundReason(),
                e.getVersion(), e.getCreatedAt(), List.of());
    }
}
