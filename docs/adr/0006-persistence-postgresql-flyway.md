# 6. Persistence: PostgreSQL, Flyway and a clean schema

- Status: Accepted
- Date: 2026-12-08

## Context

The schema was ported from Oracle and has these problems:

- no foreign keys;
- money stored as `varchar`;
- multi-valued data packed into strings (`emails`, `phonenos`);
- 0/1 numbers mixed with booleans;
- timestamps without time zones;
- junk columns (`o_descriptionxxx`, `county_id_fk`).

**There is no legacy data to migrate.**

## Decision

- PostgreSQL. **Flyway owns the schema** and Hibernate runs with `ddl-auto=validate`.
- Because there is no data to preserve, the migrations are **squashed into one clean `V1`**
  when the new schema lands. Developers reset their local database once. After that, migrations
  are append-only and never edited.
- Schema rules:
  - real foreign keys, `NOT NULL` and check constraints;
  - indexes on foreign keys and filter columns;
  - `snake_case`, singular, meaningful names;
  - `timestamptz` for moments, `date` for calendar dates;
  - money as `numeric(19,4)` plus an ISO 4217 `char(3)` currency (`Money` value object);
  - booleans as `boolean`.
- Every aggregate has `version` (optimistic locking), `created_at/by` and `updated_at/by` (filled
  by Spring Data auditing from the JWT subject, never by clients), and `deleted_at` where a
  business delete makes sense (Hibernate `@SoftDelete(strategy = TIMESTAMP)`).

## Consequences

The database enforces integrity, not just the code. Lost updates are detected. The one-time
squash breaks existing local databases, which is acceptable because there is no real data.
