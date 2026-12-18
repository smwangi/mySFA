# 2. Modular monolith with DDD where the domain is rich

- Status: Accepted
- Date: 2026-12-08

## Context

The code is organised by technical layer (`model`, `repository`, `services`, `controllers`) with
27 anemic, table-shaped entities and a generic CRUD layer. Sales, CRM, UI menus and logging are
mixed in one package, cross-references are bare numeric columns, and no business rule lives in
the domain. One team builds and deploys the system, and its scale does not justify microservices.

## Decision

Build a **modular monolith** with **Spring Modulith**: one top-level package per bounded context.

| Context | Kind | Contents |
|---|---|---|
| `shared` | shared kernel | typed ids, `Money`, auditing, API conventions, security |
| `reference` | generic subdomain | countries, regions, departments and the configurable lists (account types, stages, ...) |
| `identity` | supporting | user profile mirrored from the identity provider; teams and territories |
| `customers` | core | `Account` aggregate with its contacts |
| `catalog` | supporting | products and categories |
| `pipeline` | core | `Opportunity` aggregate (stage state machine), sales, targets |
| `fieldwork` | core | `Visit` aggregate (schedule, check-in, complete, postpone) |
| `audit`, `notifications` | supporting | event-driven audit log; outbound email with outbox |
| `assistant` | supporting | Spring AI, calling the modules' published APIs as tools, as the user (ADR 0016) |
| `integrations` | supporting | Registry of machine clients and signed outbound webhooks (ADR 0017) |

Rules:

- Contexts reference each other **only by typed id** and communicate through **domain events**
  (Spring Modulith's event publication registry acts as a transactional outbox).
- Core contexts use hexagonal layering: `domain` (aggregates with behaviour and invariants, value
  objects, events, repository interfaces), `application` (use cases, transactions,
  authorization), `api` (REST controllers, DTO records, mappers), `infrastructure` (Spring Data
  adapters).
- Aggregates may carry JPA annotations. A separate persistence model would double the code
  for little benefit at this scale. The domain layer must not depend on web, application or
  infrastructure code.
- `reference` stays plain CRUD with DTOs. Modelling generic lists as rich aggregates would be
  over-engineering.
- UI concerns (`system_menus`, `system_modules`, `colors`, colour columns) leave the backend.

## Consequences

- `ApplicationModules.verify()` (`ModularityTests`) and ArchUnit (`ArchitectureTests`) enforce
  the boundaries in every build.
- A context can later be extracted into a service along its event boundary, if scale ever
  demands it.
- The legacy `model`, `repository`, `services` and `controllers` packages are removed context
  by context.
