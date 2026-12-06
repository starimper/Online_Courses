# ADR-003: Platform libraries and version alignment

- Status: Proposed for team confirmation
- Owner: C (Platform lead), with service owners

## Decision

Use Java 21, Spring Boot 3.5.16, and Spring Cloud 2025.0.3 for this starter. Spring's official compatibility table maps Cloud 2025.0.x to Boot 3.5.x. The Gateway uses the WebFlux Server starter. Services use Spring Data JPA, Flyway, Spring Kafka, Actuator, Spring Security OAuth2 Resource Server, and springdoc-openapi. Resilience4j and Caffeine are included for the selected Catalog fallback. Testcontainers is test-scope only. The local stack pins PostgreSQL 16, Apache Kafka 4.4.0, and Prometheus 3.5.0.

## Reason

This matches the approved architecture/version lines and keeps servlet MVC dependencies out of the reactive Gateway. Versions use the Spring Boot parent and Cloud BOM where available; other libraries are pinned in root properties.

## Consequences

- Confirm version pinning with the team/instructor before adding libraries.
- Record future non-standard dependencies in an ADR before use.
- Spring Boot 3.5.16 was the last OSS release of 3.5.x. This starter follows the checkpoint's requested version lines; upgrade only by team agreement.
