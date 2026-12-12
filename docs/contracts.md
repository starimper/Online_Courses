# API and event contract checklist

This is the integration inventory from Checkpoint 1. Before coding, owners should turn these entries into agreed request/response DTOs, validation constraints, OpenAPI definitions, payload fields, error shapes, and an executable HTTP collection. All routes are prefixed with `/api/v1` even where the table below omits it.

## Identity service (A)

| Method / route | Access | Contract intent |
|---|---|---|
| `POST /auth/register` | Public | Register STUDENT or TEACHER; never accept ADMIN assignment; duplicate username/email → 409 |
| `POST /auth/login` | Public | Return `accessToken`, `expiresIn`; same generic 401 for every login failure |
| `GET /users/me` | Any authenticated user | Own profile |
| `GET /users` | ADMIN | Paged/filtered by role and query; page, size, sort |
| `GET /users/{id}` | ADMIN | One user |
| `PATCH /users/{id}/roles` | ADMIN | Update roles; reject leaving a user without a role |

Domain rules include unique username/email, password length ≥8 before BCrypt, at least one role per user, and only ADMIN may grant ADMIN. Checkpoint token: HS256, 15 minutes, issuer, subject=user UUID, username, roles, issued-at and expiry. `JWT_SECRET` is supplied by environment, at least 32 bytes; refuse to start if invalid. Seed one ADMIN, one TEACHER, two STUDENT demo users without committing production-like secrets.

## Enrollment service (B)

| Method / route | Access | Contract intent |
|---|---|---|
| `POST /enrollments` | STUDENT | Body: `courseId`, `paymentMethod`; student comes from token; return 201 PENDING |
| `GET /enrollments/{id}` | Owner, ADMIN, teacher of that course | Read one enrollment |
| `GET /enrollments/my` | STUDENT | Own paged enrollments |
| `POST /enrollments/{id}/cancel` | Owner only | 204; only PENDING/CONFIRMED |
| `POST /enrollments/{id}/complete` | Course teacher or ADMIN | 204; only CONFIRMED |
| `GET /enrollments` | Course teacher (own courses), ADMIN | Paged/filtered by status, course/student, date range |
| `GET /enrollments/{id}/history` | Owner, ADMIN | Status history |
| POST /enrollments/{id}/pay | Owner STUDENT | Confirm deferred payment |
| GET /enrollments/{id}/progress | Owner STUDENT | Lesson completion state |
| POST /enrollments/{id}/progress/{lessonId}/complete | Owner STUDENT | Complete a lesson |
| POST /enrollments/{id}/certificate | Owner STUDENT | Issue certificate after all lessons |
| GET /enrollments/certificates | STUDENT | List certificates |

Enrollment makes `GET /api/v1/courses/{id}` on Catalog before creating the PENDING row. It snapshots course title, price, and teacher id. One active enrollment per student/course; legal transitions only; history records every transition; `@Version` on the aggregate. Owners cancel their own records; ADMIN uses refund flow instead of directly cancelling.

The Catalog response used by Enrollment contains `id`, `teacherId`, `title`, and nonnegative `price`; its response may include `currency`. Course prices use KZT; omitted currency defaults to KZT, and other currencies are rejected. A 404 means the course is not available; a 409 is surfaced as a conflict and neither response contributes to the circuit-breaker failure rate.

## Catalog service (C)

| Method / route | Access | Contract intent |
|---|---|---|
| `POST /courses` | TEACHER | Create DRAFT; 201 |
| `GET /courses` | Public | Paged/filtered published courses (`q`, teacher, max price); include lesson count/free seats via projection |
| `GET /courses/{id}` | Public | Published course with free seats; Enrollment's REST query; drafts appear as 404 |
| `GET /courses/mine` | TEACHER | Own courses including drafts, paged |
| `PUT /courses/{id}` | Owner TEACHER | Update; capacity may not go below seats reserved |
| `POST /courses/{id}/publish` | Owner TEACHER | 204; require ≥1 lesson, nonnegative price, positive capacity |
| `POST /courses/{id}/lessons` | Owner TEACHER | Add lesson; 201 |
| `GET /courses/{id}/lessons` | Public | Lessons ordered |

Reserved seats may not exceed capacity. Only PUBLISHED courses may reserve seats. The seat increment must be atomic and capacity-guarded; reservation insert is in the same transaction. A duplicate release is a no-op. Do not let course updates overwrite the atomic reserved count. Seed two published courses including one with capacity 1 for the failure demo.

## Payment service (D)

| Method / route | Access | Contract intent |
|---|---|---|
| `POST /payments/{id}/refund` | ADMIN | Body reason is nonblank, max 200; 204 only when COMPLETED; publish PaymentRefunded |
| `GET /payments/{id}` | Owner, ADMIN | One payment |
| `GET /payments/my` | STUDENT | Own paged payments |
| `GET /payments/by-enrollment/{enrollmentId}` | Owner, ADMIN | Payment for the demo enrollment |
| `GET /payments/{id}/attempts` | Owner, ADMIN | Payment attempts |
| `GET /payments` | ADMIN | Paged/filtered by status/student/enrollment/date range |

There is no student payment endpoint. Events create and charge payments. One payment per enrollment; one-to-many attempts; snapshot student, amount, and payment method. Charge only when intent and seat facts are both present and the payment remains PENDING. Only COMPLETED can be refunded; money cannot be negative. Provider is conditional: stub by default, simulated provider optionally. Demo tokens: `pm_test_ok` approves; `pm_test_declined` declines; `pm_test_flaky` has one technical error then succeeds. Card data must never enter events, logs, or storage.

## Event contracts (B leads semantics; B + C integrate the shared module)

Common envelope fields: `eventId`, `type`, `version`, `occurredAt`, `enrollmentId`, `correlationId`. Payloads are plain versioned records, never entities or Java class-name headers. Before freezing payloads, agree UUID format, money/currency representation, required snapshots, optional fields, and behavior for unknown versions. Use `enrollmentId` as Kafka key.

| Event | Producer / topic | Consumer reactions |
|---|---|---|
| `EnrollmentRequested` | Enrollment / `enrollment.events` | Catalog attempts seat reservation; Payment stores intent/student/amount/method and may charge if seat fact already exists |
| `EnrollmentCancelled` | Enrollment / `enrollment.events` | Catalog releases seat; Payment cancels pending or refunds a completed payment |
| `SeatReserved` | Catalog / `catalog.events` | Enrollment can record the fact if needed; Payment marks seat reserved and may charge if intent exists |
| `SeatRejected` | Catalog / `catalog.events` | Enrollment becomes CANCELLED (`NO_SEATS`); Payment becomes CANCELLED without charge |
| `PaymentCompleted` | Payment / `payment.events` | Enrollment transitions PENDING → CONFIRMED |
| `PaymentFailed` | Payment / `payment.events` | Enrollment is cancelled; Catalog releases the seat |
| `PaymentRefunded` | Payment / `payment.events` | Enrollment is cancelled with refund reason; Catalog releases seat |

### Version 1 payload fields

All events use the shared `EventEnvelope` and are keyed by the string form of `enrollmentId`. Payloads are plain records; they never contain JPA entities or card data. Course prices use KZT for this project. Enrollment copies the Catalog title, teacher id, and price into its own record before publishing the payment intent.

| Type | Payload |
|---|---|
| `EnrollmentRequested` | `studentId`, `courseId`, `courseTitle`, `teacherId`, `amount`, `currency`, `paymentMethod` |
| `EnrollmentCancelled` | `studentId`, `courseId`, `reason` (`STUDENT_CANCELLED` or `EXPIRED_PENDING` for the five-minute stale-pending timeout) |
| `SeatReserved` | `courseId`, `teacherId` |
| `SeatRejected` | `courseId`, `reason` |
| `PaymentCompleted` | `paymentId`, `amount`, `currency` |
| `PaymentFailed` | `paymentId`, `failureCode` |
| `PaymentRefunded` | `paymentId`, `reason` |

Consumers ignore and log a known event that cannot transition the current aggregate state. Unknown event types or unsupported envelope versions are malformed and go directly to the topic's `.DLT`. Retriable processing failures are tried three times with a one-second fixed delay, then sent to the same-partition DLT.

Topics and DLTs: `enrollment.events` / `.DLT`, `catalog.events` / `.DLT`, `payment.events` / `.DLT`. All three services consume their relevant topics in their own consumer groups. Create topics explicitly, three partitions and replication factor one, with matching DLT partitions. Producer uses acks=all/idempotence and bounded block time. Consumer retry policy is three attempts, one-second fixed backoff; malformed payloads go straight to DLT. Do not assume order across topics; make reservation/release and state transitions safe when facts arrive late or more than once.

## Shared HTTP behavior to settle at contract review

- Status set: 201 with `Location`, 204, 400, 401, 403, 404, 409; Catalog fallback without cached answer gives 503.
- Common RFC 7807 ProblemDetail shape, including validation details and stable error codes.
- Page fields and sort parameter allowlist, maximum page size 100.
- OpenAPI per service; gateway hosts one aggregated Swagger UI at `/swagger-ui.html`; service docs use gateway server URL and bearer scheme.
- The one internal Catalog query is public, carries `X-Correlation-Id`, has 1-second connect and 2-second read timeout, and a Resilience4j breaker (10-call window, minimum 5, 50% failure threshold, 10-second open wait, 2 half-open calls). Timeouts, connection errors, and 5xx count as failures; 404/409 do not. Fallback returns last successful course answer for 10 minutes, excluding seat count; no cache → 503. Catalog revalidates when reserving.


