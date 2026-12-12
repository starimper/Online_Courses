package kz.kbtu.onlinecourses.enrollment.app;

import kz.kbtu.onlinecourses.common.events.*;
import kz.kbtu.onlinecourses.enrollment.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@EnableConfigurationProperties(EnrollmentTimingProperties.class)
public class EnrollmentApplicationService {
    private static final Logger log = LoggerFactory.getLogger(EnrollmentApplicationService.class);
    private final EnrollmentStore store;
    private final CatalogCoursePort catalog;
    private final ApplicationEventPublisher events;
    private final ProcessedEventStore processedEvents;
    private final Counter createdCounter;
    private final MeterRegistry meters;
    private final EnrollmentTimingProperties timing;

    public EnrollmentApplicationService(EnrollmentStore store, CatalogCoursePort catalog, ApplicationEventPublisher events,
                                        ProcessedEventStore processedEvents) {
        this(store, catalog, events, processedEvents, new SimpleMeterRegistry(), new EnrollmentTimingProperties(Duration.ofMinutes(5)));
    }

    @Autowired
    public EnrollmentApplicationService(EnrollmentStore store, CatalogCoursePort catalog, ApplicationEventPublisher events,
                                        ProcessedEventStore processedEvents, MeterRegistry meters,
                                        EnrollmentTimingProperties timing) {
        this.store = store;
        this.catalog = catalog;
        this.events = events;
        this.processedEvents = processedEvents;
        this.meters = meters;
        this.timing = timing;
        this.createdCounter = Counter.builder("enrollments_created_total").description("Created enrollments").register(meters);
    }

    @Transactional
    public Enrollment request(Actor actor, UUID courseId, String paymentMethod) {
        requireRole(actor, "STUDENT");
        CatalogCourseSnapshot course = catalog.getPublishedCourse(courseId);
        Instant now = Instant.now();
        Enrollment enrollment = Enrollment.request(actor.id(), course.id(), course.title(), course.teacherId(),
                course.price(), course.currency(), paymentMethod, now);
        Enrollment saved = store.save(enrollment);
        createdCounter.increment();
        if (!"pm_pending".equals(paymentMethod)) emitEnrollmentRequested(saved, now);
        return saved;
    }

    @Transactional
    public Enrollment pay(Actor actor, UUID id, String paymentMethod) {
        requireRole(actor, "STUDENT");
        Enrollment enrollment = required(id);
        if (!actor.id().equals(enrollment.studentId())) throw new EnrollmentErrors.Forbidden();
        if (!enrollment.choosePaymentMethod(paymentMethod)) {
            throw new EnrollmentErrors.Conflict("Only a pending enrollment can be paid");
        }
        Enrollment saved = store.save(enrollment);
        cancelledCounter(CancellationReason.STUDENT_CANCELLED);
        emitEnrollmentRequested(saved, Instant.now());
        return saved;
    }

    @Transactional(readOnly = true)
    public Enrollment get(Actor actor, UUID id) {
        Enrollment enrollment = required(id);
        if (!actor.id().equals(enrollment.studentId()) && !actor.has("ADMIN")
                && !(actor.has("TEACHER") && actor.id().equals(enrollment.teacherId()))) throw new EnrollmentErrors.Forbidden();
        return enrollment;
    }

    @Transactional(readOnly = true)
    public Page<Enrollment> mine(Actor actor, Pageable pageable) {
        requireRole(actor, "STUDENT");
        return store.search(new EnrollmentFilter(actor.id(), null, null, null, null, null), pageable);
    }

    @Transactional(readOnly = true)
    public Page<Enrollment> search(Actor actor, UUID courseId, UUID studentId, EnrollmentStatus status,
                                   Instant from, Instant to, Pageable pageable) {
        if (!actor.has("ADMIN") && !actor.has("TEACHER")) throw new EnrollmentErrors.Forbidden();
        if (from != null && to != null && !from.isBefore(to)) throw new IllegalArgumentException("from must be earlier than to");
        return store.search(new EnrollmentFilter(actor.has("ADMIN") ? studentId : null,
                actor.has("TEACHER") ? actor.id() : null, courseId, status, from, to), pageable);
    }

    @Transactional(readOnly = true)
    public List<EnrollmentHistoryEntry> history(Actor actor, UUID id) {
        Enrollment enrollment = required(id);
        if (!actor.has("ADMIN") && !actor.id().equals(enrollment.studentId())) throw new EnrollmentErrors.Forbidden();
        return enrollment.history();
    }

    @Transactional
    public void cancelByStudent(Actor actor, UUID id) {
        requireRole(actor, "STUDENT");
        Enrollment enrollment = required(id);
        if (!actor.id().equals(enrollment.studentId())) throw new EnrollmentErrors.Forbidden();
        if (!enrollment.cancel(CancellationReason.STUDENT_CANCELLED, Instant.now(), "STUDENT")) {
            throw new EnrollmentErrors.Conflict("Only pending or confirmed enrollments can be cancelled");
        }
        Enrollment saved = store.save(enrollment);
        Instant now = saved.history().getLast().occurredAt();
        emit(EventTypes.ENROLLMENT_CANCELLED, saved, correlationId(), now,
                new EnrollmentCancelledPayload(saved.studentId(), saved.courseId(), CancellationReason.STUDENT_CANCELLED.name()));
    }

    @Transactional
    public void complete(Actor actor, UUID id) {
        if (!actor.has("TEACHER") && !actor.has("ADMIN")) throw new EnrollmentErrors.Forbidden();
        Enrollment enrollment = required(id);
        if (!actor.has("ADMIN") && !actor.id().equals(enrollment.teacherId())) throw new EnrollmentErrors.Forbidden();
        try { enrollment.complete(Instant.now(), "COURSE_COMPLETED"); }
        catch (IllegalStateException invalidTransition) { throw new EnrollmentErrors.Conflict(invalidTransition.getMessage()); }
        store.save(enrollment);
    }

    @Transactional
    public void applyIncomingEvent(EventEnvelope<?> event) {
        if (processedEvents.contains(event.eventId())) {
            log.debug("Ignoring duplicate event {} ({})", event.eventId(), event.type());
            return;
        }
        Enrollment enrollment = store.findById(event.enrollmentId()).orElse(null);
        if (enrollment == null) {
            log.warn("Ignoring {} for unknown enrollment {}", event.type(), event.enrollmentId());
            markProcessed(event);
            return;
        }
        Instant occurredAt = event.occurredAt() == null ? Instant.now() : event.occurredAt();
        boolean changed;
        switch (event.type()) {
            case "SeatRejected" -> changed = enrollment.cancel(CancellationReason.NO_SEATS, occurredAt, event.type());
            case "PaymentFailed" -> changed = enrollment.cancel(CancellationReason.PAYMENT_FAILED, occurredAt, event.type());
            case "PaymentRefunded" -> changed = enrollment.cancel(CancellationReason.REFUNDED, occurredAt, event.type());
            case "PaymentCompleted" -> changed = enrollment.confirm(occurredAt, event.type());
            case "SeatReserved" -> { markProcessed(event); return; }
            default -> { log.warn("Ignoring unsupported enrollment event type {}", event.type()); markProcessed(event); return; }
        }
        if (!changed) {
            log.info("Ignoring late {} for enrollment {} in state {}", event.type(), enrollment.id(), enrollment.status());
            markProcessed(event);
            return;
        }
        store.save(enrollment);
        markProcessed(event);
    }

    public int expireStalePending() {
        Instant cutoff = Instant.now().minus(timing.pendingTimeout());
        int expired = 0;
        for (Enrollment enrollment : store.findStalePending(cutoff)) {
            if (!enrollment.cancel(CancellationReason.EXPIRED_PENDING, Instant.now(), "PENDING_TIMEOUT")) continue;
            Enrollment saved = store.save(enrollment);
            cancelledCounter(CancellationReason.EXPIRED_PENDING);
            Instant occurredAt = saved.history().getLast().occurredAt();
            emit(EventTypes.ENROLLMENT_CANCELLED, saved, UUID.randomUUID(), occurredAt,
                    new EnrollmentCancelledPayload(saved.studentId(), saved.courseId(), CancellationReason.EXPIRED_PENDING.name()));
            expired++;
        }
        return expired;
    }

    private void markProcessed(EventEnvelope<?> event) {
        processedEvents.record(event.eventId(), event.type());
    }

    private void cancelledCounter(CancellationReason reason) {
        Counter.builder("enrollments_cancelled_total").description("Cancelled enrollments")
                .tag("reason", reason.name()).register(meters).increment();
    }

    private Enrollment required(UUID id) { return store.findById(id).orElseThrow(EnrollmentErrors.NotFound::new); }

    private void emit(EventTypes type, Enrollment enrollment, UUID correlation, Instant at, Object payload) {
        events.publishEvent(new OutboundEnrollmentEvent(new EventEnvelope<>(UUID.randomUUID(), type.wireName(), 1, at,
                enrollment.id(), correlation, payload)));
    }

    private void emitEnrollmentRequested(Enrollment enrollment, Instant at) {
        emit(EventTypes.ENROLLMENT_REQUESTED, enrollment, correlationId(), at,
                new EnrollmentRequestedPayload(enrollment.studentId(), enrollment.courseId(), enrollment.courseTitle(),
                        enrollment.teacherId(), enrollment.price(), enrollment.currency(), enrollment.paymentMethod()));
    }

    private UUID correlationId() {
        try { return UUID.fromString(MDC.get("correlationId")); }
        catch (RuntimeException missing) { return UUID.randomUUID(); }
    }

    private void requireRole(Actor actor, String role) {
        if (!actor.has(role)) throw new EnrollmentErrors.Forbidden();
    }
}
