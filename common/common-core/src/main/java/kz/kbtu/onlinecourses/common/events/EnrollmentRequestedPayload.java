package kz.kbtu.onlinecourses.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record EnrollmentRequestedPayload(UUID studentId, UUID courseId, String courseTitle, UUID teacherId,
                                         BigDecimal amount, String currency, String paymentMethod) { }
