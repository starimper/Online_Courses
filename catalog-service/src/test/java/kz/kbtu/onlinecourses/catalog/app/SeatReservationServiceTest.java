package kz.kbtu.onlinecourses.catalog.app;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import kz.kbtu.onlinecourses.catalog.domain.SeatReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeatReservationServiceTest {

    @Mock
    private SeatReservationRepository seatReservationRepository;

    @Mock
    private CatalogEventPublisherPort eventPublisher;

    private SimpleMeterRegistry meterRegistry;
    private SeatReservationService service;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        service = new SeatReservationService(seatReservationRepository, eventPublisher, meterRegistry);
    }

    @Test
    void reserveSeatSuccessPublishesSeatReservedAndIncrementsMetric() {
        UUID enrollmentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        when(seatReservationRepository.tryReserveSeatAtomically(enrollmentId, courseId)).thenReturn(true);

        boolean result = service.reserveSeat(enrollmentId, courseId, correlationId);

        assertThat(result).isTrue();
        assertThat(meterRegistry.counter("seats_reserved_total").count()).isEqualTo(1.0);
        verify(eventPublisher).publishSeatReserved(enrollmentId, courseId, correlationId);
    }

    @Test
    void reserveSeatFailurePublishesSeatRejectedWithoutIncrementingMetric() {
        UUID enrollmentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        when(seatReservationRepository.tryReserveSeatAtomically(enrollmentId, courseId)).thenReturn(false);

        boolean result = service.reserveSeat(enrollmentId, courseId, correlationId);

        assertThat(result).isFalse();
        assertThat(meterRegistry.counter("seats_reserved_total").count()).isEqualTo(0.0);
        verify(eventPublisher).publishSeatRejected(enrollmentId, courseId, "NO_SEATS_OR_UNPUBLISHED", correlationId);
    }

    @Test
    void releaseSeatDelegatesIdempotently() {
        UUID enrollmentId = UUID.randomUUID();
        when(seatReservationRepository.tryReleaseSeatAtomically(enrollmentId)).thenReturn(true, false);

        assertThat(service.releaseSeat(enrollmentId)).isTrue();
        assertThat(service.releaseSeat(enrollmentId)).isFalse();
    }
}
