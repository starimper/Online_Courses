# Enrollment flow and compensation

## Success path

```mermaid
sequenceDiagram
    actor Student
    participant Gateway
    participant Enrollment
    participant Catalog
    participant Kafka
    participant Payment
    Student->>Gateway: POST /api/v1/enrollments (courseId, paymentMethod)
    Gateway->>Enrollment: validate JWT and forward request
    Enrollment->>Catalog: GET published course (correlation id)
    Catalog-->>Enrollment: title, price, teacher id
    Enrollment->>Enrollment: save PENDING + snapshot + outbox event atomically
    Enrollment-->>Student: 201 PENDING + Location
    Enrollment->>Kafka: outbox relay publishes EnrollmentRequested (key enrollmentId)
    Kafka->>Catalog: reserve seat atomically
    Catalog->>Kafka: SeatReserved
    Kafka->>Payment: receive intent + seat fact (either order)
    Payment->>Payment: charge when both facts are present
    Payment->>Kafka: PaymentCompleted
    Kafka->>Enrollment: transition PENDING → CONFIRMED
```

The HTTP response is created after the PENDING enrollment is accepted. Payment is event-driven and never called synchronously by Enrollment. Catalog is checked again while reserving; the earlier REST answer is a snapshot for the enrollment and does not promise a seat.

## Failure and compensation paths

| Failure | Event/result | Compensation / final state |
|---|---|---|
| Unknown or unpublished course | Catalog REST returns not found | No enrollment; return 404 |
| Catalog unavailable and no cached answer | Breaker fallback cannot answer | No enrollment; return 503 ProblemDetail |
| No seat | Catalog emits `SeatRejected` | Enrollment and Payment become CANCELLED; no charge |
| Payment declined (`pm_test_declined`) | Payment emits `PaymentFailed` | Enrollment becomes CANCELLED; Catalog releases seat |
| Student cancels PENDING/CONFIRMED | Enrollment emits `EnrollmentCancelled` | Catalog releases seat; Payment cancels pending charge or refunds completed payment |
| Admin refunds completed payment | Payment emits `PaymentRefunded` | Enrollment becomes CANCELLED (`REFUNDED`); Catalog releases seat |
| Malformed/poison message | Consumer retries then DLT | No business state change; inspect the DLT |

## Ordering, duplicates, and concurrency

`EnrollmentRequested` and `EnrollmentCancelled` share a topic and key, preserving order for one enrollment. The outbox relay only claims the earliest unpublished message for a key, even when multiple service instances publish concurrently. Events crossing topics can arrive in either order. Payment may create its single row from whichever relevant fact arrives first and charges only after intent and seat are both known. A cancellation prevents a late seat fact from triggering a charge. Seat release is conditional on an existing RESERVED row and is idempotent. Enrollment ignores transitions that no longer fit, persists each consumed event id in the same transaction as its state change, and records/logs the handling decision. Pending enrollments older than five minutes are cancelled and emit the same cancellation event as a student cancellation, with reason `EXPIRED_PENDING`. Optimistic versions prevent lost updates; Catalog's atomic capacity update prevents two requests taking the last seat.

The Enrollment owner implemented the transactional outbox, processed-event table, and scheduled timeout repair from the bonus plan. The Catalog and Payment owners must accept both documented cancellation reasons and keep their own consumers idempotent; this changes the shared event contract and needs their review before merge.
