# Online Courses Platform — Developer Starter

This folder is the planning and integration baseline for the INFT3132 endterm group project. It records the agreed system shape, ownership, API/event boundaries, implementation order, and the most useful lessons from the prior SIS project.

The supplied brief requires owners to understand their service and describes the course's academic-integrity and reuse rules. This starter provides shared scaffolding; service owners should review and adapt it as a team.

## Read first

1. [START_HERE.md](START_HERE.md) — working agreements, first-day integration gates, and what to build first.
2. [TEAM.md](TEAM.md) — current service and cross-cutting ownership from Checkpoint 1.
3. [docs/architecture.md](docs/architecture.md) — service boundaries, data ownership, and required technical rules.
4. [docs/contracts.md](docs/contracts.md) — API inventory and event choreography to turn into code contracts.
5. [docs/flow.md](docs/flow.md) — success, compensation, and resilience flows.
6. [docs/implementation-plan.md](docs/implementation-plan.md) — owner-specific deliverables and integration gates.
7. [docs/reference/old-project-notes.md](docs/reference/old-project-notes.md) — patterns to study in `practice8-sis3`.

## Build the starter

Requirements: JDK 21 and Maven 3.6.3 or newer. Run `mvn -DskipTests package` from this folder after Maven Central is reachable. The reactor contains `common-core`, `common-web`, `gateway`, `identity-service`, `enrollment-service`, `catalog-service`, and `payment-service`.

The code starter supplies entry points, module dependencies, per-service profile files, a shared event envelope/topic constants, basic ProblemDetail validation errors, a servlet correlation-id filter, and Gateway route placeholders. Service owners still implement domain behavior, persistence/migrations, authentication/authorization, Kafka flow, tests, observability details, and container delivery. Payload records must be finalized by B and C before service work depends on them.

Spring Boot and Cloud versions are pinned in the parent POM. The Gateway uses the WebFlux starter; do not add servlet MVC dependencies to that module.

## Proposed repository layout

```text
project-root/
├── pom.xml
├── common/
│   ├── common-core/
│   └── common-web/
├── gateway/
├── identity-service/
├── enrollment-service/
├── catalog-service/
├── payment-service/
├── infra/
├── docs/
│   └── adr/
├── http/
├── docker-compose.yml
├── .env.example
├── .gitignore
├── TEAM.md
└── README.md
```

The target Maven modules and runtime entry points are scaffolded. Service owners should still agree on API DTOs, event payload fields, configuration properties, and migration conventions before implementing parallel changes.

## Build the starter

Requirements: JDK 21 and Maven 3.6.3 or newer. Run `mvn -DskipTests package` from this folder after Maven Central is reachable. The reactor contains `common-core`, `common-web`, `gateway`, `identity-service`, `enrollment-service`, `catalog-service`, and `payment-service`.

The code starter supplies entry points, module dependencies, profiles, shared event metadata/topic names, ProblemDetail validation errors, correlation-id handling, gateway routes, Dockerfiles, and a Compose stack. Domain behavior, schemas, auth rules, event handlers, metrics, and tests remain implementation tasks in the owner plan.

## Local Compose

1. Copy `.env.example` to `.env` and keep those values local.
2. Run `docker compose up --build` from this directory. The first run builds five JVM images and initializes four PostgreSQL databases/users.
3. Only Gateway is published on host port 8080. Swagger is at `/swagger-ui.html`; Prometheus UI is routed at `/prometheus` through Gateway.
4. Stop with `docker compose down`; remove local database data only with `docker compose down -v`.

This stack is a walking-skeleton foundation. The API routes and health endpoints are scaffolded, but domain endpoints, migrations, auth validation, Kafka topic creation/handlers, and payment flows must be implemented before the business demo works.
