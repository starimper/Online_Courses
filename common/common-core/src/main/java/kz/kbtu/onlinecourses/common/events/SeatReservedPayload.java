package kz.kbtu.onlinecourses.common.events;

import java.util.UUID;

public record SeatReservedPayload(UUID courseId, UUID teacherId) { }
