CREATE TABLE enrollment (
    id UUID PRIMARY KEY,
    student_id UUID NOT NULL,
    course_id UUID NOT NULL,
    course_title VARCHAR(200) NOT NULL,
    teacher_id UUID NOT NULL,
    price NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    payment_method VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED', 'COMPLETED')),
    cancel_reason VARCHAR(32) CHECK (cancel_reason IN ('STUDENT_CANCELLED', 'EXPIRED_PENDING', 'NO_SEATS', 'PAYMENT_FAILED', 'REFUNDED')),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uq_enrollment_active_student_course
    ON enrollment (student_id, course_id)
    WHERE status IN ('PENDING', 'CONFIRMED');

CREATE INDEX ix_enrollment_student_status ON enrollment (student_id, status);
CREATE INDEX ix_enrollment_teacher_status ON enrollment (teacher_id, status);
CREATE INDEX ix_enrollment_course_status ON enrollment (course_id, status);

CREATE TABLE enrollment_status_history (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL REFERENCES enrollment(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED', 'COMPLETED')),
    cancel_reason VARCHAR(32) CHECK (cancel_reason IN ('STUDENT_CANCELLED', 'EXPIRED_PENDING', 'NO_SEATS', 'PAYMENT_FAILED', 'REFUNDED')),
    occurred_at TIMESTAMPTZ NOT NULL,
    source VARCHAR(32) NOT NULL
);

CREATE INDEX ix_enrollment_history_order ON enrollment_status_history (enrollment_id, occurred_at, id);

CREATE TABLE processed_event (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE enrollment_outbox (
    id UUID PRIMARY KEY,
    topic VARCHAR(120) NOT NULL,
    message_key VARCHAR(80) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX ix_enrollment_outbox_unpublished
    ON enrollment_outbox (created_at, id) WHERE published_at IS NULL;
