package kz.kbtu.onlinecourses.enrollment.app;

import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import kz.kbtu.onlinecourses.enrollment.domain.CancellationReason;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentErrors;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EnrollmentApplicationServiceTest {
    private EnrollmentStore store;
    private CatalogCoursePort catalog;
    private ApplicationEventPublisher events;
    private ProcessedEventStore processedEvents;
    private EnrollmentApplicationService service;

    @BeforeEach
    void setUp() {
        store = mock(EnrollmentStore.class);
        catalog = mock(CatalogCoursePort.class);
        events = mock(ApplicationEventPublisher.class);
        processedEvents = mock(ProcessedEventStore.class);
        when(store.save(any())).thenAnswer(call -> call.getArgument(0));
        when(processedEvents.contains(any())).thenReturn(false);
        service = new EnrollmentApplicationService(store, catalog, events, processedEvents);
    }

    @Test
    void requestSnapshotsCatalogAndQueuesEnrollmentRequested() {
        UUID studentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        when(catalog.getPublishedCourse(courseId)).thenReturn(new CatalogCourseSnapshot(courseId, teacherId,
                "Java", new BigDecimal("100.00"), "KZT"));

        Enrollment result = service.request(new Actor(studentId, java.util.Set.of("STUDENT")), courseId, "pm_test_ok");

        assertEquals(EnrollmentStatus.PENDING, result.status());
        assertEquals("Java", result.courseTitle());
        assertEquals(teacherId, result.teacherId());
        verify(store).save(result);
        verify(events).publishEvent((Object) argThat((Object event) -> event instanceof OutboundEnrollmentEvent outbound
                && outbound.envelope().type().equals(EventTypes.ENROLLMENT_REQUESTED.wireName())
                && outbound.envelope().enrollmentId().equals(result.id())));
    }

    @Test
    void duplicatePaymentEventIsIgnoredWithoutRepeatingTransition() {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        Enrollment pending = enrollment();
        when(store.findById(id)).thenReturn(Optional.of(pending));
        when(processedEvents.contains(eventId)).thenReturn(true);
        EventEnvelope<Object> event = new EventEnvelope<>(eventId, "PaymentCompleted", 1, Instant.now(), id,
                UUID.randomUUID(), java.util.Map.of());

        service.applyIncomingEvent(event);

        assertEquals(EnrollmentStatus.PENDING, pending.status());
        verify(store, never()).findById(any());
        verify(store, never()).save(any());
        verify(processedEvents, never()).record(any(), any());
    }

    @Test
    void firstPaymentEventChangesStateAndRecordsItsId() {
        UUID eventId = UUID.randomUUID();
        Enrollment pending = enrollment();
        EventEnvelope<Object> event = new EventEnvelope<>(eventId, "PaymentCompleted", 1, Instant.now(), pending.id(),
                UUID.randomUUID(), java.util.Map.of());
        when(store.findById(pending.id())).thenReturn(Optional.of(pending));

        service.applyIncomingEvent(event);

        assertEquals(EnrollmentStatus.CONFIRMED, pending.status());
        verify(store).save(pending);
        verify(processedEvents).record(eventId, "PaymentCompleted");
    }

    @Test
    void timeoutCancelsStalePendingAndQueuesTheNormalCancellationEvent() {
        Enrollment pending = enrollment();
        when(store.findStalePending(any())).thenReturn(List.of(pending));

        assertEquals(1, service.expireStalePending());

        assertEquals(EnrollmentStatus.CANCELLED, pending.status());
        assertEquals(CancellationReason.EXPIRED_PENDING, pending.cancellationReason());
        verify(store).save(pending);
        verify(events).publishEvent((Object) argThat((Object event) -> event instanceof OutboundEnrollmentEvent outbound
                && outbound.envelope().type().equals(EventTypes.ENROLLMENT_CANCELLED.wireName())
                && outbound.envelope().enrollmentId().equals(pending.id())));
    }

    @Test
    void onlyTheOwningStudentCanCancel() {
        Enrollment pending = enrollment();
        when(store.findById(pending.id())).thenReturn(Optional.of(pending));
        Actor owner = new Actor(pending.studentId(), java.util.Set.of("STUDENT"));
        Actor otherStudent = new Actor(UUID.randomUUID(), java.util.Set.of("STUDENT"));

        assertThrows(EnrollmentErrors.Forbidden.class, () -> service.cancelByStudent(otherStudent, pending.id()));
        service.cancelByStudent(owner, pending.id());

        assertEquals(EnrollmentStatus.CANCELLED, pending.status());
        assertEquals(CancellationReason.STUDENT_CANCELLED, pending.cancellationReason());
        verify(store, times(1)).save(pending);
        verify(events, times(1)).publishEvent(any(Object.class));
    }

    @Test
    void teacherSearchIsAlwaysScopedToTheAuthenticatedTeacher() {
        UUID teacherId = UUID.randomUUID();
        PageRequest page = PageRequest.of(0, 10);
        when(store.search(any(), eq(page))).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));

        service.search(new Actor(teacherId, java.util.Set.of("TEACHER")), UUID.randomUUID(), UUID.randomUUID(),
                EnrollmentStatus.PENDING, null, null, page);

        verify(store).search(argThat(filter -> filter.teacherId().equals(teacherId) && filter.studentId() == null), eq(page));
    }

    private Enrollment enrollment() {
        return Enrollment.request(UUID.randomUUID(), UUID.randomUUID(), "Java", UUID.randomUUID(),
                new BigDecimal("100.00"), "KZT", "pm_test_ok", Instant.now());
    }
}
