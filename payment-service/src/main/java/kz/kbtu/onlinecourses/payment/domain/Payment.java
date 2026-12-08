package kz.kbtu.onlinecourses.payment.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Payment {

    private final UUID id;
    private final UUID enrollmentId;
    private UUID studentId;
    private Money money;
    private String paymentMethod;
    private PaymentStatus status;
    private boolean intentReceived;
    private boolean seatReserved;
    private String refundReason;
    private final Long version;
    private final Instant createdAt;
    private final List<PaymentAttempt> attempts;

    private Payment(UUID id, UUID enrollmentId, UUID studentId, Money money, String paymentMethod,
                    PaymentStatus status, boolean intentReceived, boolean seatReserved,
                    String refundReason, Long version, Instant createdAt, List<PaymentAttempt> attempts) {
        this.id = id;
        this.enrollmentId = enrollmentId;
        this.studentId = studentId;
        this.money = money;
        this.paymentMethod = paymentMethod;
        this.status = status;
        this.intentReceived = intentReceived;
        this.seatReserved = seatReserved;
        this.refundReason = refundReason;
        this.version = version;
        this.createdAt = createdAt;
        this.attempts = new ArrayList<>(attempts);
    }

    public static Payment startFor(UUID enrollmentId, Instant now) {
        if (enrollmentId == null) {
            throw new IllegalArgumentException("enrollmentId is required");
        }
        return new Payment(UUID.randomUUID(), enrollmentId, null, null, null,
                PaymentStatus.PENDING, false, false, null, null, now, List.of());
    }

    public static Payment restore(UUID id, UUID enrollmentId, UUID studentId, Money money,
                                  String paymentMethod, PaymentStatus status,
                                  boolean intentReceived, boolean seatReserved,
                                  String refundReason, Long version, Instant createdAt,
                                  List<PaymentAttempt> attempts) {
        return new Payment(id, enrollmentId, studentId, money, paymentMethod, status,
                intentReceived, seatReserved, refundReason, version, createdAt, attempts);
    }

    public void recordIntent(UUID studentId, Money money, String paymentMethod) {
        if (intentReceived) {
            return;
        }
        if (studentId == null || money == null || paymentMethod == null || paymentMethod.isBlank()) {
            throw new IllegalArgumentException("Payment intent is incomplete");
        }
        this.studentId = studentId;
        this.money = money;
        this.paymentMethod = paymentMethod;
        this.intentReceived = true;
    }

    public void markSeatReserved() {
        this.seatReserved = true;
    }

    public boolean cancel() {
        if (status != PaymentStatus.PENDING) {
            return false;
        }
        status = PaymentStatus.CANCELLED;
        return true;
    }

    public boolean canCharge() {
        return status == PaymentStatus.PENDING && intentReceived && seatReserved;
    }

    public void recordAttempt(AttemptOutcome outcome, String errorCode, Instant at) {
        if (!canCharge()) {
            throw new IllegalStateException("Payment " + id + " cannot be charged in status " + status);
        }
        attempts.add(new PaymentAttempt(UUID.randomUUID(), attempts.size() + 1, outcome, errorCode, at));
        switch (outcome) {
            case APPROVED -> status = PaymentStatus.COMPLETED;
            case DECLINED -> status = PaymentStatus.FAILED;
            case TECHNICAL_ERROR -> { }
        }
    }

    public void fail() {
        if (status != PaymentStatus.PENDING) {
            throw new IllegalStateException("Only a pending payment can fail, current status: " + status);
        }
        status = PaymentStatus.FAILED;
    }

    public void refund(String reason) {
        if (status != PaymentStatus.COMPLETED) {
            throw new PaymentConflictException("Only a completed payment can be refunded, current status: " + status);
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Refund reason is required");
        }
        status = PaymentStatus.REFUNDED;
        refundReason = reason;
    }

    public String lastErrorCode() {
        return attempts.isEmpty() ? null : attempts.get(attempts.size() - 1).errorCode();
    }

    public UUID id() { return id; }
    public UUID enrollmentId() { return enrollmentId; }
    public UUID studentId() { return studentId; }
    public Money money() { return money; }
    public String paymentMethod() { return paymentMethod; }
    public PaymentStatus status() { return status; }
    public boolean isIntentReceived() { return intentReceived; }
    public boolean isSeatReserved() { return seatReserved; }
    public String refundReason() { return refundReason; }
    public Long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public List<PaymentAttempt> attempts() { return List.copyOf(attempts); }
}