# Implementation plan and integration gates

## Owner deliverables

| Owner | Service work | Cross-cutting deliverables | Done when |
|---|---|---|---|
| A — Bekzat | Identity entities/migrations, register/login/profile/admin endpoints, validation, unit/slice/DB tests | JWT issuer and claim contract; validation rules in all services; gateway auth filter; role and ownership integration guidance; secret handling | Every service can validate a real token; public routes work; invalid/missing token gets 401; insufficient role gets 403; identity rules are tested. |
| B — Ruslan | Enrollment aggregate/history/migrations/endpoints/tests; lifecycle and API ownership rules | Kafka event semantics/contracts, choreography, compensation, retry/DLT handling | Contract merged early; success and decline/cancel flows work; concurrency and invalid transitions are covered; event ordering assumptions are explicit. |
| C — Alibi | Catalog course/lesson/reservation entities, migrations/endpoints/tests; reservation concurrency | Root Maven reactor and BOM; common modules/build integration; reactive Gateway routing/docs aggregation; Dockerfiles and Compose | All modules build from root; Gateway is the API entry point and the optional frontend is published only for the browser demo; health-checked Compose starts; seat limit is atomic and verified. |
| D — Beknur | Payment/payment-attempt entities, migrations/endpoints/tests; conditional provider | Shared Testcontainers conventions; Actuator readiness/liveness; Prometheus metrics; structured logs | Provider paths work; tests cover event join/decline/refund; metrics scrape; correlation id is visible across the flow. |

The person listed is accountable, not the only contributor. Each owner integrates auth and common behavior into their service. Do not commit a service's implementation on behalf of its owner.

## Suggested sequence and merge gates

### Gate 0 — repository agreement

- Create the Git repository, protect `main`, add `.gitignore` and safe `.env.example` before secrets can enter history.
- Confirm Spring Boot 3.5.x / Spring Cloud 2025.0.x compatibility and pin exact versions; Java 21 and Maven reactor from root.
- Add architecture, team, flow, and at least two accepted ADRs. Set the target module list and profiles (`dev`, `test`, `docker`).
- Agree event and HTTP contracts listed in `contracts.md`; do not let service-specific payload assumptions drift.

### Gate 1 — walking skeleton (Checkpoint 2)

- Every service and Gateway starts in Compose with health checks and a reachable readiness probe; Gateway publishes port 8080; the optional browser demo publishes port 3000.
- Flyway migrates each DB independently; app users cannot access other databases.
- Login and JWT validation work through Gateway and directly at a protected service.
- At least one event travels end to end on Kafka with the agreed key and correlation id.
- From a clean clone, the single documented command starts the stack.

### Gate 2 — service completeness

- Each business service meets the two-entity/one-to-many, six-endpoint, search, validated-write, and tested-domain-rule minimum.
- Every service has separate schema and seed migrations, DTO/entity/domain mapping, ProblemDetail errors, role/ownership enforcement, OpenAPI, unit and `@WebMvcTest` tests.
- Each service has a PostgreSQL Testcontainers test; Kafka services also test the real Kafka interactions; concurrency rules are exercised.
- Pagination has a sort allowlist, size cap 100, and no N+1 behavior.

### Gate 3 — end-to-end reliability

- Success path and at least one demanded failure path are runnable from the HTTP collection.
- Cancellation/refund and seat release converge correctly despite cross-topic event order and late facts.
- Consumers have retry/DLT; malformed messages are demonstrable in the proper DLT.
- Catalog timeout, circuit-breaker opening, cached fallback, no-cache 503, and recovery can be shown.

### Gate 4 — defence ready

- `mvn verify` is green on a clean checkout; fresh-clone Compose instructions work on the defence laptop.
- README includes prerequisites, environment setup, ports/URLs, demo users, payment tokens, HTTP collection and demo sequence.
- Prometheus scrapes a custom business metric; structured logs carry the Gateway correlation id through REST and Kafka.
- Team has a 25-minute plan: 5-minute presentation, 8-minute demo, 6-minute code review, 6-minute individual questions. Slides ≤10.
- Push tag `v1.0.0` 24 hours before the defence; no post-tag changes count.

## Minimum PR description

Each PR states: owning service/area, requirement addressed, migration/config changes, contract impact, tests run, demo effect, and reviewer questions. Cross-service contract changes require affected service owners to review. Do not merge generated or borrowed code that its owner cannot explain.

## Bonus backlog (only after required gates)

The checkpoint identifies Caffeine fallback within the selected REST resilience design; keep this behavior because it is part of the chosen fallback. Enrollment owner B has also implemented the three B-assigned bonuses: five-minute scheduled cancellation of stale pending records, transactional processed-event deduplication, and a transactional outbox. The outbox is at-least-once and preserves order per enrollment key; downstream consumers still need idempotency. CI, JaCoCo, virtual threads, end-to-end test, and Grafana remain optional work for their listed owners. Bonuses are capped at +1 and only recover lost points, so verify the required flow before adding more.

