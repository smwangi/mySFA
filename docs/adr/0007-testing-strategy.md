# 7. Testing strategy

- Status: Accepted
- Date: 2026-12-08

## Context

Tests used H2 in PostgreSQL-compatibility mode, which can hide PostgreSQL-specific behaviour.
Nothing checked architectural rules, and there was no CI.

## Decision

| Level | Tool | Purpose |
|---|---|---|
| Domain | Plain JUnit | Aggregate invariants and state machines, no Spring. |
| Module | Spring Modulith `@ApplicationModuleTest` | One context in isolation, including its published events. |
| Web | `@WebMvcTest` + mocked JWTs | Request/response contract, validation, error format, and the 401/403/scoped-404 matrix per endpoint. |
| Persistence and integration | Testcontainers **PostgreSQL** (`TestcontainersConfiguration`) | Real database, real Flyway migrations, Hibernate schema validation. H2 is not used. |
| Application | `@SpringBootTest` (`MySfaApplicationTests`) | Full wiring starts. |
| Architecture | `ApplicationModules.verify()` + ArchUnit | Module boundaries, layering, coding rules. |

CI (GitHub Actions) runs `./mvnw verify` on every push and pull request. CodeQL scans the Java
code and the workflows, and Dependabot keeps dependencies current.

## Consequences

Tests need Docker: it is preinstalled on CI runners, and locally Docker Desktop, OrbStack or
Colima works. Integration tests take a few seconds longer in exchange for testing what runs
in production.
