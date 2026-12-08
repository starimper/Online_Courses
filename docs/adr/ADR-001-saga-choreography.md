# ADR-001: Coordinate the enrollment workflow by Kafka choreography

- Status: Accepted in Checkpoint 1; validate at repository kickoff
- Decision owners: B (event semantics), all service owners (consumer behavior)
- Date: Project kickoff

## Context

A student enrollment depends on current Catalog data, a capacity reservation, and a payment result. The requirements need asynchronous state changes across multiple independently owned services and a compensating action when a downstream step fails. A central orchestrator would own cross-service process logic and add a runtime component the project does not require.

## Decision

Use choreography through three Kafka topics: `enrollment.events`, `catalog.events`, and `payment.events`. Enrollment performs the one synchronous Catalog query before creating a PENDING enrollment. Each service then reacts to versioned facts and writes only its own database. Declined payment or cancellation causes compensating events to cancel the enrollment and release the seat; a completed payment may be refunded.

## Consequences

- Service ownership remains local and no service writes another database.
- Payment must join intent and seat facts in either arrival order; cross-topic order is not guaranteed.
- Consumers need safe handling for late or duplicate facts, bounded retries, and DLTs. Enrollment stores consumed event IDs in the same transaction as state changes.
- Correlation id and enrollment id must travel through REST and events.
- The team must test success, decline, no-seat, cancellation/refund, and malformed-event scenarios.
- Enrollment uses a transactional outbox so accepted state changes cannot lose their events if Kafka is unavailable. The relay preserves per-enrollment message order; delivery remains at least once, so consumers still need idempotency.
- Enrollment expires pending records after five minutes and emits `EnrollmentCancelled` with `EXPIRED_PENDING`; Catalog and Payment must handle this reason as a normal cancellation.

## Alternatives considered

- Central orchestration: not selected; adds coordinator ownership and couples the coordinator to all process steps.
- Synchronous calls between all services: not selected; increases runtime coupling and does not meet the event-driven state-change requirement.
