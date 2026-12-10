package kz.kbtu.onlinecourses.payment.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Payments", description = "Payment status, attempts, admin search and refunds")
@SecurityRequirement(name = "bearerAuth")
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

    @Operation(summary = "Get a payment by id (owner or ADMIN)")
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public PaymentResponse get(@PathVariable UUID id, Authentication auth) {
        return mapper.toResponse(queries.get(id, currentUser(auth)));
    }

    @Operation(summary = "List my payments (STUDENT), newest first")
    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public PagedResponse<PaymentResponse> my(@ParameterObject @PageableDefault(size = 20) Pageable pageable,
                                             Authentication auth) {
        return mapper.toPage(queries.my(currentUser(auth), pageable));
    }

    @Operation(summary = "Get the payment of an enrollment (owner or ADMIN)")
    @GetMapping("/by-enrollment/{enrollmentId}")
    @PreAuthorize("isAuthenticated()")
    public PaymentResponse byEnrollment(@PathVariable UUID enrollmentId, Authentication auth) {
        return mapper.toResponse(queries.getByEnrollment(enrollmentId, currentUser(auth)));
    }

    @Operation(summary = "List charge attempts of a payment (owner or ADMIN)")
    @GetMapping("/{id}/attempts")
    @PreAuthorize("isAuthenticated()")
    public List<PaymentAttemptResponse> attempts(@PathVariable UUID id, Authentication auth) {
        return queries.attempts(id, currentUser(auth)).stream().map(mapper::toResponse).toList();
    }

    @Operation(summary = "Search payments with filters and paging (ADMIN)")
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

    @Operation(summary = "Refund a completed payment (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Refunded, PaymentRefunded event sent"),
            @ApiResponse(responseCode = "400", description = "Reason is blank or too long"),
            @ApiResponse(responseCode = "403", description = "Not an ADMIN"),
            @ApiResponse(responseCode = "404", description = "Payment not found"),
            @ApiResponse(responseCode = "409", description = "Payment is not COMPLETED")
    })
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