package kz.kbtu.onlinecourses.enrollment.app;

import java.math.BigDecimal;
import java.util.UUID;

public record CatalogCourseSnapshot(UUID id, UUID teacherId, String title, BigDecimal price, String currency) { }
