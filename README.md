# Online Courses Platform — Developer Starter

This folder is the planning and integration baseline for the INFT3132 endterm group project. It records the agreed system shape, ownership, API/event boundaries, implementation order, and the most useful lessons from the prior SIS project.

The supplied brief requires owners to understand their service and describes the course's academic-integrity and reuse rules. This starter provides shared scaffolding; service owners should review and adapt it as a team.

## Read first

1. [START_HERE.md](START_HERE.md) — working agreements, first-day integration gates, and what to build first.
2. [TEAM.md](TEAM.md) — current service and cross-cutting ownership from Checkpoint 1.
3. [CONTRIBUTING.md](CONTRIBUTING.md) — branch, review, secret-safety, and submission rules.
4. [docs/architecture.md](docs/architecture.md) — service boundaries, data ownership, and required technical rules.
5. [docs/contracts.md](docs/contracts.md) — API inventory and event choreography to turn into code contracts.
6. [docs/flow.md](docs/flow.md) — success, compensation, and resilience flows.
7. [docs/implementation-plan.md](docs/implementation-plan.md) — owner-specific deliverables and integration gates.
8. [docs/reference/old-project-notes.md](docs/reference/old-project-notes.md) — patterns to study in `practice8-sis3`.

## Build the starter

Requirements: JDK 21 and Maven 3.6.3 or newer. Run `mvn -DskipTests package` from this folder after Maven Central is reachable. The reactor contains `common-core`, `common-web`, `gateway`, `identity-service`, `enrollment-service`, `catalog-service`, and `payment-service`.

The repository includes Identity JWT issuance, Gateway JWT validation, and shared downstream JWT validation infrastructure. Service owners remain responsible for their endpoint-specific role and ownership rules, domain behavior, persistence/migrations, Kafka flow, service tests, observability details, and container delivery. Payload records must be finalized by B and C before service work depends on them.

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

## Authentication and authorization

Identity issues HS256 access tokens with issuer `online-courses-identity`, a UUID `sub`, `username`, `roles`, `iat`, and `exp`; the configured access-token lifetime is 15 minutes. Set the same environment-provided `JWT_SECRET` for Identity, Gateway, Enrollment, Catalog, and Payment. It must contain at least 32 UTF-8 bytes. The `.env.example` value is only a local placeholder.

Gateway validates bearer tokens and forwards the original `Authorization` header. Enrollment, Catalog, and Payment independently validate the signature, issuer, expiration, issued-at, UUID subject, and role claims using common-web. Roles map to `ROLE_STUDENT`, `ROLE_TEACHER`, and `ROLE_ADMIN`. The common-web fallback denies application requests when a service has not defined its own security chain.

Registration and login are public. Catalog course search, published-course reads, and lesson reads are public; `/api/v1/courses/mine` and write operations are protected. Other service endpoints require authentication, with endpoint roles and ownership enforced by their service. Health, API documentation, and monitoring exposure should be restricted to trusted networks in public deployments.

## Run tests

From the repository root, run `mvn test` for the Maven reactor. Some integration tests use Testcontainers and require Docker. For a compile/package check without running tests, use `mvn -DskipTests package`.

The GitHub Actions workflow runs the same Maven verification on pushes to `main` and on pull requests. A ready-to-run REST Client walkthrough is in [http/online-courses.http](http/online-courses.http); see [http/README.md](http/README.md) for the local demo sequence.

## Local Compose

1. Copy `.env.example` to `.env` and keep those values local.
2. Run `docker compose up --build` from this directory. The first run builds five JVM images and initializes four PostgreSQL databases/users.
3. Only Gateway is published on host port 8080. Swagger is at `/swagger-ui.html`; Prometheus UI is routed at `/prometheus` through Gateway.
4. Stop with `docker compose down`; remove local database data only with `docker compose down -v`.

The current stack includes the core course, enrollment, identity, and payment endpoints, Kafka saga handlers, migrations, and JWT validation in Gateway and downstream services. Use the Docker-profile demo accounts below for local role-based workflows. The local payment provider accepts `pm_test_ok`, `pm_test_declined`, and `pm_test_flaky`.

### Local demo accounts

When Compose starts `identity-service` with the `docker` profile, it creates these accounts if they do not already exist. Set the four `DEMO_*_PASSWORD` values in `.env`; the values in `.env.example` are local placeholders and must not be reused in a public deployment.

| Role | Username | Password variable |
|---|---|---|
| ADMIN | `demo-admin` | `DEMO_ADMIN_PASSWORD` |
| TEACHER | `demo-teacher` | `DEMO_TEACHER_PASSWORD` |
| STUDENT | `demo-student-1` | `DEMO_STUDENT_ONE_PASSWORD` |
| STUDENT | `demo-student-2` | `DEMO_STUDENT_TWO_PASSWORD` |

Passwords are not stored in the repository's user migration; the seeder hashes the local values with BCrypt and does not reset existing accounts on restart.
