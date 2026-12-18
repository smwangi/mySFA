# Architecture Decision Records

Each significant architectural decision is recorded here as a short Markdown file
([format](0001-record-architecture-decisions.md)). ADRs are immutable once accepted: to change a
decision, add a new ADR that supersedes the old one and update the old one's status.

| ADR | Title | Status |
|-----|-------|--------|
| [0001](0001-record-architecture-decisions.md) | Record architecture decisions | Accepted |
| [0002](0002-modular-monolith-with-ddd.md) | Modular monolith with DDD where the domain is rich | Accepted |
| [0003](0003-authentication-external-identity-provider.md) | Authentication through an external identity provider | Accepted, amended by 0010 |
| [0004](0004-uuidv7-identifiers.md) | UUIDv7 identifiers | Accepted |
| [0005](0005-api-conventions.md) | HTTP API conventions | Accepted |
| [0006](0006-persistence-postgresql-flyway.md) | Persistence: PostgreSQL, Flyway and a clean schema | Accepted |
| [0007](0007-testing-strategy.md) | Testing strategy | Accepted |
| [0008](0008-incremental-schema-replacement.md) | Replace the schema incrementally, squash at the end | Accepted |
| [0009](0009-reference-data.md) | Reference data: one table per list, shared shape, stable codes | Accepted |
| [0010](0010-identity-and-access.md) | Identity and access: staff directory, groups and navigation in mySFA | Accepted |
| [0011](0011-customers-and-data-scoping.md) | Customers: accounts, contacts and data scoping | Accepted |
| [0012](0012-catalog.md) | Catalog: products, prices and money in the API | Accepted |
| [0013](0013-pipeline.md) | Pipeline: opportunities, stage transitions, sales and targets | Accepted |
| [0014](0014-fieldwork-and-mobile-sync.md) | Fieldwork: visits and the mobile change feed | Accepted |
| [0015](0015-audit-and-notifications.md) | Audit log and email notifications | Accepted |
| [0016](0016-assistant.md) | Assistant: tool calling as the user, with confirmation for changes | Accepted |
| [0017](0017-integrations.md) | Integrations: registered machine clients and signed webhooks | Accepted |
