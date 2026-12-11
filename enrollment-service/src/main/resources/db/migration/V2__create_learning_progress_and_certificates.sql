CREATE TABLE lesson_progress (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL REFERENCES enrollment(id) ON DELETE CASCADE,
    lesson_id UUID NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_lesson_progress_enrollment_lesson UNIQUE (enrollment_id, lesson_id)
);

CREATE INDEX ix_lesson_progress_enrollment ON lesson_progress (enrollment_id, completed_at);

CREATE TABLE certificate (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL UNIQUE REFERENCES enrollment(id) ON DELETE CASCADE,
    student_id UUID NOT NULL,
    course_id UUID NOT NULL,
    course_title VARCHAR(200) NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_certificate_student ON certificate (student_id, issued_at);
