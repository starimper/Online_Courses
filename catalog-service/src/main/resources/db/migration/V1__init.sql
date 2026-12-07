CREATE TABLE course (
    id UUID PRIMARY KEY,
    teacher_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    price NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    reserved_seats INTEGER NOT NULL DEFAULT 0 CHECK (reserved_seats >= 0 AND reserved_seats <= capacity),
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT', 'PUBLISHED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE lesson (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES course(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    position INTEGER NOT NULL CHECK (position > 0),
    duration_minutes INTEGER NOT NULL DEFAULT 30 CHECK (duration_minutes > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_lesson_course_position UNIQUE (course_id, position)
);

CREATE TABLE seat_reservation (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL UNIQUE,
    course_id UUID NOT NULL REFERENCES course(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL CHECK (status IN ('RESERVED', 'RELEASED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_course_status ON course(status);
CREATE INDEX idx_course_teacher_id ON course(teacher_id);
CREATE INDEX idx_lesson_course_position ON lesson(course_id, position);
CREATE INDEX idx_seat_reservation_course_id ON seat_reservation(course_id);
