CREATE TABLE payment (
    id              UUID PRIMARY KEY,
    enrollment_id   UUID        NOT NULL UNIQUE,
    student_id      UUID,
    amount          NUMERIC(12, 2) CHECK (amount >= 0),
    currency        VARCHAR(3),
    payment_method  VARCHAR(40),
    status          VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED', 'REFUNDED', 'CANCELLED')),
    intent_received BOOLEAN     NOT NULL DEFAULT FALSE,
    seat_reserved   BOOLEAN     NOT NULL DEFAULT FALSE,
    refund_reason   VARCHAR(200),
    version         BIGINT      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_payment_intent CHECK (
        NOT intent_received
            OR (student_id IS NOT NULL AND amount IS NOT NULL AND currency IS NOT NULL AND payment_method IS NOT NULL)
        )
);

CREATE TABLE payment_attempt (
    id UUID PRIMARY KEY,
    payment_id UUID NOT NULL REFERENCES payment(id) ON DELETE CASCADE,
    attempt_no INTEGER NOT NULL CHECK (attempt_no > 0),
    outcome VARCHAR(20) NOT NULL CHECK (outcome IN ('APPROVED', 'DECLINED', 'TECHNICAL_ERROR')),
    error_code VARCHAR(60),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_attempt_payment_no UNIQUE (payment_id, attempt_no)
);

CREATE INDEX idx_payment_student_id ON payment(student_id);
CREATE INDEX idx_payment_status ON payment (status);
CREATE INDEX idx_payment_created_at ON payment(created_at);
CREATE INDEX idx_payment_attempt_payment_id ON payment_attempt(payment_id);