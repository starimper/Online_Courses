package kz.kbtu.onlinecourses.payment.app;

import kz.kbtu.onlinecourses.payment.domain.AttemptOutcome;

public record ChargeResult(AttemptOutcome outcome, String errorCode) {

    public static ChargeResult approved() {
        return new ChargeResult(AttemptOutcome.APPROVED, null);
    }

    public static ChargeResult declined(String code) {
        return new ChargeResult(AttemptOutcome.DECLINED, code);
    }

    public static ChargeResult technicalError(String code) {
        return new ChargeResult(AttemptOutcome.TECHNICAL_ERROR, code);
    }
}