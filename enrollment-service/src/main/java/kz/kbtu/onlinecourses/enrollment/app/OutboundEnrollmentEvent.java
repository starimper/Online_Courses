package kz.kbtu.onlinecourses.enrollment.app;

import kz.kbtu.onlinecourses.common.events.EventEnvelope;

public record OutboundEnrollmentEvent(EventEnvelope<?> envelope) { }
