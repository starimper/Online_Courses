package kz.kbtu.onlinecourses.catalog.app;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import kz.kbtu.onlinecourses.catalog.domain.SeatReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SeatReservationService {

    private static final Logger log = LoggerFactory.getLogger(SeatReservationService.class);

    private final SeatReservationRepository seatReservationRepository;
    private final CatalogEventPublisherPort eventPublisher;
    private final Counter seatsReservedCounter;

    public SeatReservationService(SeatReservationRepository seatReservationRepository,
                                  CatalogEventPublisherPort eventPublisher,
                                  MeterRegistry meterRegistry) {
        this.seatReservationRepository = seatReservationRepository;
        this.eventPublisher = eventPublisher;
        this.seatsReservedCounter = Counter.builder("seats_reserved_total")
                .description("Total seats successfully reserved in catalog-service")
                .register(meterRegistry);
    }

    @Transactional
    public boolean reserveSeat(UUID enrollmentId, UUID courseId, UUID correlationId) {
        boolean reserved = seatReservationRepository.tryReserveSeatAtomically(enrollmentId, courseId);
        if (reserved) {
            seatsReservedCounter.increment();
            log.info("Seat reserved for enrollmentId={} courseId={}", enrollmentId, courseId);
            eventPublisher.publishSeatReserved(enrollmentId, courseId, correlationId);
        } else {
            log.info("Seat rejected for enrollmentId={} courseId={}", enrollmentId, courseId);
            eventPublisher.publishSeatRejected(enrollmentId, courseId, "NO_SEATS_OR_UNPUBLISHED", correlationId);
        }
        return reserved;
    }

    @Transactional
    public boolean releaseSeat(UUID enrollmentId) {
        boolean released = seatReservationRepository.tryReleaseSeatAtomically(enrollmentId);
        if (released) {
            log.info("Seat released for enrollmentId={}", enrollmentId);
        } else {
            log.debug("Seat release no-op for enrollmentId={}", enrollmentId);
        }
        return released;
    }
}
