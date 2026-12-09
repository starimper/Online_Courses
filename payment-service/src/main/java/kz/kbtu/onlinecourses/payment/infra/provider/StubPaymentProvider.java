package kz.kbtu.onlinecourses.payment.infra.provider;

import kz.kbtu.onlinecourses.payment.app.ChargeResult;
import kz.kbtu.onlinecourses.payment.app.PaymentProvider;
import kz.kbtu.onlinecourses.payment.domain.Money;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ConditionalOnProperty(name = "payment.provider", havingValue = "stub", matchIfMissing = true)
public class StubPaymentProvider implements PaymentProvider {

    static final String OK = "pm_test_ok";
    static final String DECLINED = "pm_test_declined";
    static final String FLAKY = "pm_test_flaky";

    @Override
    public ChargeResult charge(UUID paymentId, Money money, String paymentMethod, int attemptNo) {
        return switch (paymentMethod) {
            case OK -> ChargeResult.approved();
            case DECLINED -> ChargeResult.declined("CARD_DECLINED");
            case FLAKY -> attemptNo == 1
                    ? ChargeResult.technicalError("PROVIDER_TIMEOUT")
                    : ChargeResult.approved();
            default -> ChargeResult.declined("UNKNOWN_PAYMENT_METHOD");
        };
    }
}
