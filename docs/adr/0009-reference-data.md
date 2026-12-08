# 9. Reference data: one table per list, shared shape, stable codes

- Status: Accepted
- Date: 2026-12-08

## Context

mySFA has thirteen lookup lists (countries, regions, industries, sales stages, ...). Other
contexts point at them, clients show them in pickers, and integrations need to exchange values
with other systems. The legacy schema had one ad-hoc table per list, with inconsistent columns,
numeric ids that differ between environments, and UI concerns such as colours mixed in.

Reference data is a generic subdomain (ADR 0002): it deserves consistency, not rich modelling.

## Decision

- **One table per list**, each a real foreign-key target, never a single "lookup" table with a
  type column. Every table has the same core columns: UUIDv7 `id`, `version`, audit columns,
  `deleted_at`, `code`, `name`, `description`, `active`. Lists that need more add columns:
  regions have a `country_id`; sales stages have `position`, `probability` and `outcome`.
- **`code` is the stable key**: upper-case, unique within the list (or within the country, for
  regions) among items that are not deleted, and never changed after creation. Integrations
  match on codes. Seeded items also have fixed ids, the same in every environment.
- **Retire, don't delete.** `active = false` retires a value: it stays valid on existing records
  but is no longer offered. `DELETE` is a soft delete for mistakes; the code becomes free again.
- **Shared code where the shape is shared.** The ten lists with only the core columns use one
  generic service and an abstract controller; each list still has its own controller class,
  path and OpenAPI tag. Countries, regions and sales stages have explicit controllers, because
  their rules differ: countries are the fixed ISO 3166-1 list (no create or delete), regions
  belong to an active country, and a stage's outcome never changes (WON is always 100%, LOST
  always 0%).
- **The standard HTTP conventions apply** (ADR 0005): `/api/v1/<list>`, cursor pagination,
  ETag and `If-Match` on `PATCH` (JSON Merge Patch) and `DELETE`, `Idempotency-Key` on `POST`.
  Every role may read; only `ADMIN` may change.
- **Modules own their access rules.** The reference module declares its URL rules in a
  `RequestAuthorizationRules` bean instead of a central list in the shared kernel; the shared
  security configuration applies every module's rules and denies anything else.
- **Seeds are migrations.** Sensible defaults for every list, and all ISO countries, ship as a
  Flyway migration. Business-specific lists (regions, product categories) start empty.
- **Colours are gone.** They are a front-end concern.

## Consequences

Adding a list with the core shape takes an entity, a repository, a service bean, a small
controller and a migration. Clients handle every list the same way. Lists stay in creation
order; clients sort for display (sales stages by `position`). Other contexts will reference
items by id, and read them through a published API of this module when they need one.
