package kz.kbtu.onlinecourses.common.events;

import java.time.Instant;
import java.util.UUID;

/** Shared event metadata. Add immutable payload records only after contract review. */
public record EventEnvelope<T>(UUID eventId, String type, int version, Instant occurredAt,
                               UUID enrollmentId, UUID correlationId, T payload) { }
