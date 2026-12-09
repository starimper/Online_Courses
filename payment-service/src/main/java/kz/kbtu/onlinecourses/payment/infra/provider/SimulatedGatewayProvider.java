package kz.kbtu.onlinecourses.payment.infra.provider;

import kz.kbtu.onlinecourses.payment.app.ChargeResult;
import kz.kbtu.onlinecourses.payment.app.PaymentProperties;
import kz.kbtu.onlinecourses.payment.app.PaymentProvider;
import kz.kbtu.onlinecourses.payment.domain.Money;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Component
@ConditionalOnProperty(name = "payment.provider", havingValue = "simulated")
public class SimulatedGatewayProvider implements PaymentProvider {

    private final PaymentProperties.Simulated settings;

    public SimulatedGatewayProvider(PaymentProperties properties) {
        this.settings = properties.simulated();
    }

    @Override
    public ChargeResult charge(UUID paymentId, Money money, String paymentMethod, int attemptNo) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        try {
            Thread.sleep(random.nextInt(settings.maxLatencyMs() + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ChargeResult.technicalError("INTERRUPTED");
        }
        if (random.nextDouble() < settings.errorRate()) {
            return ChargeResult.technicalError("GATEWAY_ERROR");
        }
        return StubPaymentProvider.DECLINED.equals(paymentMethod)
                ? ChargeResult.declined("CARD_DECLINED")
                : ChargeResult.approved();
    }
}