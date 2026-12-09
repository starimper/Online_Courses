package kz.kbtu.onlinecourses.payment.infra.persistence;

import jakarta.persistence.*;
import kz.kbtu.onlinecourses.payment.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;


@Entity
@Table(name = "payment")
public class PaymentEntity {

    @Id
    private UUID id;

    @Column(name = "enrollment_id", nullable = false, unique = true, updatable = false)
    private UUID enrollmentId;

    @Column(name = "student_id")
    private UUID studentId;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(length = 3)
    private String currency;

    @Column(name = "payment_method", length = 40)
    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "intent_received", nullable = false)
    private boolean intentReceived;

    @Column(name = "seat_reserved", nullable = false)
    private boolean seatReserved;

    @Column(name = "refund_reason", length = 200)
    private String refundReason;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attemptNo ASC")
    private List<PaymentAttemptEntity> attempts = new ArrayList<>();

    protected PaymentEntity() { }

    public PaymentEntity(UUID id, UUID enrollmentId, Instant createdAt) {
        this.id = id;
        this.enrollmentId = enrollmentId;
        this.createdAt = createdAt;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public void addAttempt(PaymentAttemptEntity attempt) {
        attempt.setPayment(this);
        attempts.add(attempt);
    }

    public UUID getId() { return id; }
    public UUID getEnrollmentId() { return enrollmentId; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public List<PaymentAttemptEntity> getAttempts() { return attempts; }

    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }

    public boolean isIntentReceived() { return intentReceived; }
    public void setIntentReceived(boolean intentReceived) { this.intentReceived = intentReceived; }

    public boolean isSeatReserved() { return seatReserved; }
    public void setSeatReserved(boolean seatReserved) { this.seatReserved = seatReserved; }

    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
}
