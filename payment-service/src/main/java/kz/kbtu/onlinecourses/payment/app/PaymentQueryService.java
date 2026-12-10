package kz.kbtu.onlinecourses.payment.app;

import kz.kbtu.onlinecourses.payment.domain.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PaymentQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "status", "amount");

    private final PaymentRepository payments;

    public PaymentQueryService(PaymentRepository payments) {
        this.payments = payments;
    }

    public Payment get(UUID id, CurrentUser user) {
        Payment payment = payments.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Payment " + id + " not found"));
        checkAccess(payment, user);
        return payment;
    }

    public Payment getByEnrollment(UUID enrollmentId, CurrentUser user) {
        Payment payment = payments.findByEnrollmentId(enrollmentId)
                .orElseThrow(() -> new PaymentNotFoundException("No payment for enrollment " + enrollmentId));
        checkAccess(payment, user);
        return payment;
    }

    public List<PaymentAttempt> attempts(UUID id, CurrentUser user) {
        return get(id, user).attempts();
    }

    public Page<Payment> my(CurrentUser user, Pageable pageable) {
        return payments.findByStudentId(user.id(), safe(pageable));
    }

    public Page<Payment> search(PaymentFilter filter, Pageable pageable) {
        return payments.search(filter, safe(pageable));
    }

    private void checkAccess(Payment payment, CurrentUser user) {
        if (user.admin()) {
            return;
        }
        if (!user.id().equals(payment.studentId())) {
            throw new PaymentAccessDeniedException("You can only see your own payments");
        }
    }

    private Pageable safe(Pageable pageable) {
        int size = Math.min(Math.max(1, pageable.getPageSize()), MAX_PAGE_SIZE);
        Sort sort = Sort.unsorted();
        for (Sort.Order order : pageable.getSort()) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new PaymentValidationException("Unsupported sort field: " + order.getProperty()
                        + ". Allowed: " + SORT_FIELDS);
            }
            sort = sort.and(Sort.by(order));
        }
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Direction.DESC, "createdAt");
        }
        return PageRequest.of(Math.max(0, pageable.getPageNumber()), size, sort);
    }
}
