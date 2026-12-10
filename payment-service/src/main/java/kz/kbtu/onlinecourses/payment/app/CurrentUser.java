package kz.kbtu.onlinecourses.payment.app;

import java.util.UUID;

public record CurrentUser(UUID id, boolean admin) {}
