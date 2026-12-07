package kz.kbtu.onlinecourses.enrollment.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StaleEnrollmentScheduler {
    private static final Logger log = LoggerFactory.getLogger(StaleEnrollmentScheduler.class);
    private final EnrollmentApplicationService service;

    public StaleEnrollmentScheduler(EnrollmentApplicationService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${app.enrollment.expiry-scan-interval-ms:60000}")
    public void expireStalePendingEnrollments() {
        int count = service.expireStalePending();
        if (count > 0) log.info("Cancelled {} stale pending enrollments", count);
    }
}
