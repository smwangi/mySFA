# 8. Replace the schema incrementally, squash at the end

- Status: Accepted (refines the timing in [ADR 0006](0006-persistence-postgresql-flyway.md))
- Date: 2026-12-08

## Context

ADR 0006 decided to squash all migrations into one clean `V1` "when the new schema lands", and
the plan placed that squash in Phase 3. But the 27 legacy entities keep using the legacy tables
until their bounded contexts replace them, in Phases 4–9. Squashing earlier would mean deleting
tables that running code still needs, or replacing every context in one large, risky change.

## Decision

- Each bounded context adds its clean tables in **new, append-only migrations** (`V5__...`),
  and **drops the legacy tables it replaces** in the same pull request.
- Once the last legacy table is gone, the migrations are **squashed into a single `V1`**. This
  is still allowed because there is no production data (ADR 0006). Developers reset their local
  database once at that point.
- Cross-cutting tables owned by the shared kernel (e.g. `idempotency_keys`) are added the same
  way.

## Consequences

Every pull request leaves the application working and its schema validated. For a while the
database holds old and new tables side by side, each owned by exactly one context.
