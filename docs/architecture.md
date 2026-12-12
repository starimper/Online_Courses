# Architecture and bounded contexts

## System map

```mermaid
flowchart LR
    Client --> Gateway
    Gateway --> Identity
    Gateway --> Enrollment
    Gateway --> Catalog
    Gateway --> Payment
    Enrollment -->|GET course query, timeout + circuit breaker| Catalog
    Enrollment <-->|enrollment.events| Kafka
    Catalog <-->|catalog.events| Kafka
    Payment <-->|payment.events| Kafka
    Identity --- IdentityDB[(identity_db)]
    Enrollment --- EnrollmentDB[(enrollment_db)]
    Catalog --- CatalogDB[(catalog_db)]
    Payment --- PaymentDB[(payment_db)]
    IdentityDB --- Postgres[(one PostgreSQL container, four databases/users)]
    EnrollmentDB --- Postgres
    CatalogDB --- Postgres
    PaymentDB --- Postgres
```

The diagram represents deployment/data boundaries, not every event direction. Clients call only the Gateway. The only direct service-to-service HTTP call is Enrollment → Catalog, before an enrollment is created. All other cross-service state changes use Kafka. A single Kafka KRaft broker and one PostgreSQL container are enough; PostgreSQL has four databases and four separate users. Do not add Kubernetes, database sharing, or extra infrastructure.

## Bounded contexts and ownership

| Context | Service | Owns | Does not own |
|---|---|---|---|
| Identity | Identity | `app_user`, `user_role`; registration, login, roles, token issuance | Other services' users/authorization tables |
| Enrollment (core) | Enrollment | `enrollment`, status history; lifecycle from PENDING through final state | Course, seat, or payment records |
| Catalog | Catalog | `course`, `lesson`, `seat_reservation`; published content and seat capacity | Enrollment/payment state |
| Payment | Payment | `payment`, `payment_attempt`; simulated charge/refund and payment state | Enrollment/course lifecycle |
| Edge | Gateway | routing, gateway token check, correlation id, CORS, aggregated API docs | Business data or business rules |

Services reference other service records by UUID only. No cross-database foreign keys or shared tables. Copy required external facts into a local snapshot: enrollment stores course title/price/teacher; payment stores student id/amount/method. Identity is source of truth for users; other services validate JWTs and do not query Identity tables.

## Required internal service shape

`web → app → domain ← infra` (the approved checkpoint names the persistence adapter `infra`). Controllers accept/return DTOs and call application services; application services own transaction boundaries; domain aggregates enforce invariants; infra adapts repositories, JPA, Kafka, and REST. DTOs, domain objects, and JPA entities remain separate. Use constructor injection and hand-written mappers or MapStruct. Keep common modules limited to event/contracts/constants, error formatting, correlation and approved security/test utilities; never put domain logic in common.

## Deployment and port map

| Component | Compose port | Database | Host-published? |
|---|---:|---|---|
| Gateway | 8080 | none | Yes |
| Identity | 8081 | `identity_db` | No |
| Enrollment | 8082 | `enrollment_db` | No |
| Catalog | 8083 | `catalog_db` | No |
| Payment | 8084 | `payment_db` | No |
| Frontend (optional) | 3000 | none | Yes, browser demo only |

PostgreSQL, Kafka, and Prometheus are internal Compose services. Prometheus scrapes each service directly on the Compose network. Service-to-service addresses use Compose names.

## Cross-cutting invariants

- All public API routes are under `/api/v1`; use Bean Validation, DTOs, RFC 7807 ProblemDetail, and agreed status codes.
- Identity issues HS256 JWTs with issuer `online-courses-identity`, UUID `sub`, username, roles, `iat`, and `exp` (15 minutes). Set the same environment-provided `JWT_SECRET` for Identity, Gateway, and each downstream service; it must contain at least 32 UTF-8 bytes. Never use the `.env.example` placeholder outside local development.
- Gateway validates JWT signatures, issuer, expiration, issued-at, and roles before forwarding the original `Authorization` header. Enrollment, Catalog, and Payment independently validate the same token using the common-web `JwtDecoder` and role converter, including requiring a UUID subject; common-web provides a fail-closed fallback chain only when an application has not defined its own chain.
- `roles` must be a non-empty array containing only STUDENT, TEACHER, and/or ADMIN; the shared converter maps them to `ROLE_STUDENT`, `ROLE_TEACHER`, and `ROLE_ADMIN`. Protected service operations also retain their service-owned method and ownership checks. Student identity comes from the JWT, never the request body.
- Public API routes are Identity `POST /api/v1/auth/register` and `/api/v1/auth/login`, and Catalog `GET /api/v1/courses`, `/api/v1/courses/{id}`, and `/api/v1/courses/{id}/lessons`. Protected routes require a valid JWT; service method security applies the endpoint-specific role and ownership rules.
- Health/info, API documentation, Gateway Prometheus metrics, and the `/prometheus/**` UI route are also permitted by the current security configuration; review operational endpoint exposure before public deployment.
- Use Flyway only (`ddl-auto=validate`), V1 schema and separate V2 seed migration, explicit application-layer transactions, and `open-in-view=false`.
- Use UUID identifiers and UTC instants in shared contracts. Do not rely on cross-topic Kafka ordering; consumers must handle the business facts in either arrival order.
- Kafka events use `enrollmentId` as key, have an envelope with `eventId`, `type`, `version`, `occurredAt`, `enrollmentId`, `correlationId`, and use explicit topics/DLTs with three partitions and replication factor one.
- Enrollment and Payment use optimistic locking. Catalog seat reservation uses an atomic capacity-guarded update in the same transaction as its reservation row; duplicate release is harmless.
- No N+1 list queries; whitelist sort fields and cap page size at 100.
- Do not add libraries beyond standard Spring starters without an ADR. Pin Spring versions after checking the official compatibility table, as the checkpoint specifies.

## Service minimums

Each of the four business services needs at least two JPA entities with a one-to-many relation, at least six endpoints, a paged/filtered search endpoint, a validated write endpoint, and a domain rule covered by unit tests. The Gateway is not a business service and does not count toward this minimum.





