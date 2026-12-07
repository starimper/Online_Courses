package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import kz.kbtu.onlinecourses.enrollment.domain.CancellationReason;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "enrollment_status_history")
public class EnrollmentHistoryJpaEntity {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false) private EnrollmentJpaEntity enrollment;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private EnrollmentStatus status;
    @Enumerated(EnumType.STRING) @Column(name = "cancel_reason", length = 32) private CancellationReason cancellationReason;
    @Column(name = "occurred_at", nullable = false) private Instant occurredAt;
    @Column(nullable = false, length = 32) private String source;

    protected EnrollmentHistoryJpaEntity() { }
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public EnrollmentJpaEntity getEnrollment() { return enrollment; }
    public void setEnrollment(EnrollmentJpaEntity enrollment) { this.enrollment = enrollment; }
    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
    public CancellationReason getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(CancellationReason cancellationReason) { this.cancellationReason = cancellationReason; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
