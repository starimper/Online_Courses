package kz.kbtu.onlinecourses.payment.app;

import kz.kbtu.onlinecourses.payment.domain.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class PaymentQueryServiceTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentQueryService service = new PaymentQueryService(payments);
    private final UUID owner = UUID.randomUUID();

    private Payment paymentOf(UUID studentId) {
        Payment p = Payment.startFor(UUID.randomUUID(), Instant.now());
        p.recordIntent(studentId, new Money(new BigDecimal("100.00"), "KZT"), "pm_test_ok");
        when(payments.findById(p.id())).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void owner_canSeeOwnPayment() {
        Payment p = paymentOf(owner);
        assertThat(service.get(p.id(), new CurrentUser(owner, false))).isSameAs(p);
    }

    @Test
    void otherStudent_isDenied() {
        Payment p = paymentOf(owner);
        assertThatThrownBy(() -> service.get(p.id(), new CurrentUser(UUID.randomUUID(), false)))
                .isInstanceOf(PaymentAccessDeniedException.class);
    }

    @Test
    void admin_canSeeAnyPayment() {
        Payment p = paymentOf(owner);
        assertThat(service.get(p.id(), new CurrentUser(UUID.randomUUID(), true))).isSameAs(p);
    }

    @Test
    void unknownSortField_isRejected() {
        assertThatThrownBy(() -> service.my(new CurrentUser(owner, false),
                PageRequest.of(0, 20, Sort.by("studentId"))))
                .isInstanceOf(PaymentValidationException.class);
    }
}