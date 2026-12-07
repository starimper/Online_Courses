package kz.kbtu.onlinecourses.common.events;

import java.util.UUID;

public record SeatRejectedPayload(UUID courseId, String reason) { }
