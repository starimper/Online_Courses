# Start Here: team implementation guide

## What we are building

A Java 21, Spring Boot microservice backend for online courses. Teachers publish courses. Students enroll in a published course and pay through a simulated provider. Enrollment, Catalog, and Payment coordinate the process with Kafka; Enrollment calls Catalog synchronously once to validate/read current course data before creating an enrollment. A Spring Cloud Gateway is the only client entry point.

The required system has five deployable application components: Gateway plus Identity, Enrollment, Catalog, and Payment. Each business service owns its PostgreSQL database, migrations, and records. Kafka carries state changes. No service reads another service's database.

## Course and authorship constraints

- Every member owns one service end to end and one cross-cutting area. Owners should write at least 80% of their service and be ready to explain/change it at the defence.
- Work through feature branches and pull requests into protected `main`; another member approves each merge. Every member reviews at least one PR from every other member.
- Keep commits and reviews spread across both project weeks. Keep attribution clear for code reused from the author's own SIS work.
- Do not commit secrets, including in history. Commit `.env.example` with fake values and ignore `.env` and private key files before the first commit.
- Record every non-standard library in an ADR. Keep bonuses out of the critical path until the required demo works.

## Day-one integration gates

Before service implementation branches diverge, agree and publish:

1. The Maven reactor modules and package naming, Java/Spring/Spring Cloud versions, service ports, local/run profiles, and configuration property names.
2. The common event envelope, event payload records, topic names, Kafka key, correlation propagation, and compatibility/versioning rules. B owns the event design; C owns the common modules/build integration. Merge a compiling contract early.
3. Exact REST DTOs and error/status behavior for Enrollment → Catalog. Keep the single outbound call; don't add hidden service calls.
4. JWT claim names, issuer, role authority mapping, token secret configuration, public route list, and ownership-check pattern. A publishes a token example that all service owners can validate.
5. One migration/seed convention per database, demo identities/courses, payment test tokens, and clean-clone startup behavior.
6. A walking-skeleton definition: all five applications launch in Compose, login works, and one event reaches its consumer. Keep a short-lived vertical slice on `main` early.

## Build in this order

1. **Repository and contracts:** C establishes root Maven modules and Compose outline; B publishes event/API contracts; A publishes JWT shape; D agrees shared test and observability conventions. All agree before contracts are treated as stable.
2. **Walking skeleton:** containers, health checks, service startup, gateway routes, migrations, login, and one Kafka event end to end.
3. **Owned services:** each owner implements the domain, validated API, database migrations, tests, docs, and security for their service.
4. **Saga and failure paths:** reserve/release seats, payment success/decline, cancellation/refund, retries, and DLT.
5. **Resilience and verification:** Catalog timeout/breaker/fallback; access rules; unit/slice/Testcontainers coverage; concurrency checks.
6. **Delivery and defence:** Prometheus, correlation logs, Swagger aggregation, request collection, fresh-clone run, scripted demo, v1.0.0 tag 24 hours before defence.

## Required demo checklist

From a fresh clone, bring up the Compose stack and show healthy containers; register/login; show a protected call without a token (401) and with an insufficient role (403); run successful enrollment/payment and show state in each service; trigger `pm_test_declined` and show cancellation/seat release; show a business metric and correlation id; stop Catalog and demonstrate breaker fallback/recovery; route a malformed event to a DLT. Keep the defence slides to at most 10 and every member speaks.

## Scope decisions

Do the required behavior before bonuses. The chosen checkpoint design includes the Caffeine last-known Catalog answer as part of the required circuit-breaker fallback. Other caching, scheduling, idempotent-consumer tables, outbox, CI, JaCoCo, Grafana, and end-to-end test are bonus items in the project documents; decide on them only after the required flow is green. Do not copy the old SIS source wholesale: reuse only code a member personally authored and identify it in the commit message and at defence.
