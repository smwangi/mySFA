# 4. UUIDv7 identifiers

- Status: Accepted
- Date: 2026-12-08

## Context

Primary keys are database sequences. They are guessable, they leak record volumes, and a client
cannot know an id before the server responds. The mobile app must create visits and contacts
offline and sync later.

## Decision

Aggregates use **UUIDv7** ids: time-ordered, so B-tree indexes stay compact, unlike random v4.
In code they are wrapped in typed records (`AccountId`, `OpportunityId`) so ids of different
kinds cannot be mixed up. Clients **may supply** the id on create, which makes offline creation
and retries safe; the server generates one when it is absent. Reference-data rows use the same
scheme for uniformity.

## Consequences

- Ids are opaque in URLs and safe to expose to third parties.
- Creating with an id that already exists returns 409 unless the payload is identical, in which
  case the create is treated as an idempotent replay.
- The sequences added in V2 are dropped when the schema is squashed (ADR 0006).
