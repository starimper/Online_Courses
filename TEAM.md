# Team ownership

| Member / role | Service owner | Cross-cutting ownership | Integration boundary |
|---|---|---|---|
| Bekenov Bekzat — A, Security lead | `identity-service` | JWT issuance and validation, gateway authentication filter, roles and ownership rules across services | Agree token issuer/claims/roles with all service owners; provide usable token example early. |
| Baidaev Ruslan — B, Integration lead | `enrollment-service` (core) | Kafka topics and event contracts, enrollment flow and compensation, retry/DLT handling | Publish common event/API contracts early; coordinate with Catalog and Payment consumers. |
| Tolegen Alibi — C, Platform lead | `catalog-service` | Maven parent and common modules, gateway, Dockerfiles, Compose | Keep module builds and contracts consumable by every owner; gateway remains reactive. |
| Otesin Beknur — D, Quality lead | `payment-service` | Testcontainers setup, Actuator/Prometheus metrics, structured logging | Provide shared test conventions and prove event ordering/failure behavior with integration coverage. |

## Shared agreements

- One owner is accountable for each service, but each member reviews every teammate's PR at least once and the team integrates together.
- A service owner owns its domain model, migrations, API, tests, security rules, and service documentation.
- B owns event semantics and integration behavior. C owns the common module implementation/build plumbing; B and C merge and validate event contracts together.
- Cross-cutting ownership does not transfer domain decisions to the cross-cutting owner. For example A implements shared auth plumbing, while each service owner defines and tests endpoint-level authorization/ownership.
- If membership or scope changes, update this file and raise conflicts with the instructor before checkpoint 2.
