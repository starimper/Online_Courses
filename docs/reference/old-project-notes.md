# Old SIS project: what to reuse as reference

The sibling `practice8-sis3` project is a useful study/reference project. It is a single Spring Boot deployable with Course, Enrollment, Schedule, Notification, and Security features; the endterm is a different system split across four independently deployed services and a reactive Gateway. Use the old project to learn patterns and test ideas, not as the new architecture.

## Particularly useful patterns to study

- `README.md`, SIS 2 structure: package by feature with `web → app → domain ← infra`; controllers use application services; API DTO, domain object, and persistence entity are separate; hand-written mappers; constructor injection.
- Course and Enrollment features: domain invariants, repository ports/adapters, transaction boundaries in app services, in-memory test adapters, paging sort allowlist, `@Version`, and an atomic seat counter.
- `src/main/resources/db/migration`: Flyway-only DDL and separate seed migration; database constraints back up important domain rules.
- `shared/web/ApiExceptionHandler` and security configuration: common ProblemDetail behavior and role-to-authority mapping ideas. Endterm gateway is reactive and must not use MVC dependencies.
- SIS 3 `schedule/infra`: typed timeouts, resilient outbound client, breaker, fallback, and tests. New flow needs a specific stale Catalog-answer fallback and 503 when no answer exists.
- `enrollment/infra/kafka` and `notification/infra/kafka`: explicit topics, key by aggregate id, JSON without Java type headers, retry/DLT configuration, consumer group, and integration test shape.
- `enrollment/infra/outbox`: practice for transactional outbox. Outbox is a bonus in the endterm plan, not part of the required baseline.
- `PRACTICE8.md`: multi-stage Docker/Compose/health-check ideas. The endterm should build each service from repository root and publish only Gateway.

## Reuse and attribution rule

The endterm brief permits a member to reuse their own SIS 1–4 code. Confirm who authored each reused file before copying. Mark reuse in the commit message and have the owner explain it at defence. Do not copy code from another teammate or a public source without allowed attribution; the course academic-integrity rule applies. The project owner must be able to explain every line in their own service.

## Differences to keep visible

| SIS reference | Endterm target |
|---|---|
| One app with internal features | Four business deployables plus Gateway |
| Course and Enrollment use one database and can query each other's repositories | Separate databases and users; no cross-service database reads |
| Some code paths call between feature services in-process | Enrollment makes exactly one HTTP query to Catalog; all cross-service state changes use Kafka |
| Existing SIS JWT setup is not automatically the agreed endterm token design | HS256 shared secret, issuer/subject/roles contract validated by every service and Gateway |
| Single-app Spring MVC security configuration | Gateway is reactive and has its own JWT filter/error handling |
| Existing schema/events are for a different domain lifecycle | New UUID-based versioned event envelope and seven event types from Checkpoint 1 |

## Reference-project caveats

- Its Maven build is a single Spring Boot 3.3.4 application; it is not a ready-made multi-module Boot 3.5 / Spring Cloud 2025.0 parent.
- Practice 7 uses RS256, while Checkpoint 1 selects HS256 for the endterm. Reuse conceptual patterns only after adapting to the agreed claims, issuer, shared-secret rules, and Gateway behavior.
- Practice 7 explicitly documents missing ownership rules and request-body student IDs. The endterm requires student identity from the token and ownership enforcement in every service.
- The old project's feature modules share persistence/runtime and its existing event/outbox schemas do not match the new bounded contexts or seven-event contract.
- Its README states that parts of the Spring/SIS 2–3 implementation were not compiled or run in that authoring environment. Read its verification notes; do not infer that every existing test or container behavior is known-good.
