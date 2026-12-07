-- Seed data: two published courses, including one with capacity = 1 for SeatRejected demo.
INSERT INTO course (id, teacher_id, title, description, price, currency, capacity, reserved_seats, status)
VALUES
    (
        '11111111-1111-1111-1111-111111111101',
        '22222222-2222-2222-2222-222222222201',
        'Spring Boot Microservices',
        'Production-ready Spring Boot 3, PostgreSQL, Kafka, and Docker Compose.',
        49.99,
        'USD',
        30,
        0,
        'PUBLISHED'
    ),
    (
        '11111111-1111-1111-1111-111111111102',
        '22222222-2222-2222-2222-222222222201',
        'Kafka Saga Workshop (Single Seat)',
        'Hands-on choreography saga workshop with strictly 1 seat for capacity-limit demo.',
        29.00,
        'USD',
        1,
        0,
        'PUBLISHED'
    );

INSERT INTO lesson (id, course_id, title, content, position, duration_minutes)
VALUES
    (
        '33333333-3333-3333-3333-333333333301',
        '11111111-1111-1111-1111-111111111101',
        'Layered Architecture and DDD',
        'Structuring web, app, domain, and infra layers cleanly.',
        1,
        35
    ),
    (
        '33333333-3333-3333-3333-333333333302',
        '11111111-1111-1111-1111-111111111101',
        'Flyway Migrations and Avoiding N+1',
        'Using DTO projections and entity graphs for fast queries.',
        2,
        40
    ),
    (
        '33333333-3333-3333-3333-333333333303',
        '11111111-1111-1111-1111-111111111101',
        'Resilient Inter-Service Communication',
        'Combining REST circuit breakers with Kafka events.',
        3,
        45
    ),
    (
        '33333333-3333-3333-3333-333333333304',
        '11111111-1111-1111-1111-111111111102',
        'Event Choreography Basics',
        'Designing idempotent consumers and dead-letter topics.',
        1,
        30
    ),
    (
        '33333333-3333-3333-3333-333333333305',
        '11111111-1111-1111-1111-111111111102',
        'Atomic Seat Reservations',
        'Preventing overselling with conditional SQL updates.',
        2,
        35
    );
