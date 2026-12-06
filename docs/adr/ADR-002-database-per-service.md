# ADR-002: Give each service its own PostgreSQL database and credentials

- Status: Accepted in Checkpoint 1; validate at repository kickoff
- Decision owners: C (platform), each service owner for schema/migrations
- Date: Project kickoff

## Context

The project requires independently owned service data and explicitly forbids one service reading another service's tables. A single PostgreSQL container is sufficient for the class project, but shared credentials or one shared schema would weaken that boundary.

## Decision

Run one PostgreSQL container with four databases and four separate application users: `identity_db`, `enrollment_db`, `catalog_db`, and `payment_db`. Each service has its own Flyway migrations and seed migration and receives only its database credentials. Cross-service references are UUIDs, without cross-database foreign keys.

## Consequences

- Each owner can evolve a schema through Flyway without coordinating table changes with another service.
- Cross-service reads use the one approved Enrollment → Catalog REST call; state changes use Kafka.
- Enrollment and Payment store snapshots of the external facts they need.
- Compose must initialize all databases/users before application health checks pass.
- Integration tests should exercise each service's migrations against its own database.

## Alternatives considered

- Separate PostgreSQL containers: valid isolation but unnecessary resource and Compose overhead for this project.
- Shared database/user or shared schema: rejected because ownership and access are not adequately isolated.
