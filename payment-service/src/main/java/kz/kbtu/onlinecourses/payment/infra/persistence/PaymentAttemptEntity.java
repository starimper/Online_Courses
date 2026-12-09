package kz.kbtu.onlinecourses.payment.infra.persistence;

import jakarta.persistence.*;
import kz.kbtu.onlinecourses.payment.domain.AttemptOutcome;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_attempt")
public class PaymentAttemptEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private PaymentEntity payment;

    @Column(name = "attempt_no", nullable = false)
    private int attemptNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttemptOutcome outcome;

    @Column(name = "error_code", length = 60)
    private String errorCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PaymentAttemptEntity() { }

    public PaymentAttemptEntity(UUID id, int attemptNo, AttemptOutcome outcome, String errorCode, Instant createdAt) {
        this.id = id;
        this.attemptNo = attemptNo;
        this.outcome = outcome;
        this.errorCode = errorCode;
        this.createdAt = createdAt;
    }

    void setPayment(PaymentEntity payment) { this.payment = payment; }

    public UUID getId() { return id; }
    public int getAttemptNo() { return attemptNo; }
    public AttemptOutcome getOutcome() { return outcome; }
    public String getErrorCode() { return errorCode; }
    public Instant getCreatedAt() { return createdAt; }
}