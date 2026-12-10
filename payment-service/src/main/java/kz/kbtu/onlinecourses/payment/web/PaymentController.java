package kz.kbtu.onlinecourses.payment.web;

import jakarta.validation.Valid;
import kz.kbtu.onlinecourses.payment.app.CurrentUser;
import kz.kbtu.onlinecourses.payment.app.PaymentProcessingService;
import kz.kbtu.onlinecourses.payment.app.PaymentQueryService;
import kz.kbtu.onlinecourses.payment.domain.PaymentFilter;
import kz.kbtu.onlinecourses.payment.domain.PaymentStatus;
import kz.kbtu.onlinecourses.payment.web.dto.*;
import org.slf4j.MDC;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";
    private static final String CORRELATION_KEY = "correlationId";

    private final PaymentQueryService queries;
    private final PaymentProcessingService processing;
    private final PaymentApiMapper mapper;

    public PaymentController(PaymentQueryService queries, PaymentProcessingService processing,
                             PaymentApiMapper mapper) {
        this.queries = queries;
        this.processing = processing;
        this.mapper = mapper;
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public PaymentResponse get(@PathVariable UUID id, Authentication auth) {
        return mapper.toResponse(queries.get(id, currentUser(auth)));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public PagedResponse<PaymentResponse> my(@ParameterObject @PageableDefault(size = 20) Pageable pageable,
                                             Authentication auth) {
        return mapper.toPage(queries.my(currentUser(auth), pageable));
    }

    @GetMapping("/by-enrollment/{enrollmentId}")
    @PreAuthorize("isAuthenticated()")
    public PaymentResponse byEnrollment(@PathVariable UUID enrollmentId, Authentication auth) {
        return mapper.toResponse(queries.getByEnrollment(enrollmentId, currentUser(auth)));
    }

    @GetMapping("/{id}/attempts")
    @PreAuthorize("isAuthenticated()")
    public List<PaymentAttemptResponse> attempts(@PathVariable UUID id, Authentication auth) {
        return queries.attempts(id, currentUser(auth)).stream().map(mapper::toResponse).toList();
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PagedResponse<PaymentResponse> search(
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) UUID studentId,
            @RequestParam(required = false) UUID enrollmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        PaymentFilter filter = new PaymentFilter(status, studentId, enrollmentId, from, to);
        return mapper.toPage(queries.search(filter, pageable));
    }

    @PostMapping("/{id}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refund(@PathVariable UUID id, @Valid @RequestBody RefundRequest request) {
        processing.refund(id, request.reason(), correlationId());
    }

    private CurrentUser currentUser(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> ROLE_ADMIN.equals(a.getAuthority()));
        return new CurrentUser(userId, admin);
    }

    private UUID correlationId() {
        String value = MDC.get(CORRELATION_KEY);
        return value != null ? UUID.fromString(value) : null;
    }
}