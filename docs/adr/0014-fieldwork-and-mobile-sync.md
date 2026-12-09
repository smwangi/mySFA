# 14. Fieldwork: visits and the mobile change feed

- Status: Accepted
- Date: 2026-12-09

## Context

The legacy `account_visits` table held visits as loose columns. References were bare numbers.
The other staff who went along were packed into a 20-character string, and the contacts who
were present were free text. A visit's state was spread over numeric flags (`activity_status`,
`ispostphoned`) that any update could overwrite. Postponing kept no record of the old time.
A calendar colour (`v_color`) was stored with each visit. Opportunities pointed at the visit
they came from through a bare `visit_id`.

Field reps will use a mobile app with poor connectivity. It needs to keep a local copy of
their visits, create visits offline, and catch up cheaply, including on deletions.

## Decision

A `fieldwork` module with a **Visit** aggregate. It keeps every legacy field:

| Legacy | Now |
|---|---|
| `account_id_fk` | `accountId`: required, and visible to the caller |
| `visitreason`, `visitdescription` | `reason` (required), `description` |
| `startdate`, `enddate` | `scheduledStart`, `scheduledEnd` (instants; the end must be after the start) |
| `visitlead` | `leadId`: the visit's owner for data scoping |
| `visitothers` | `attendeeIds`: other staff, one row each, active users only |
| `present` | `contactIds`: the account's contacts who took part, one row each |
| `updates` | `notes`: the visit report |
| `activity_status` | `activityTypeId` (reference list). `visitModeId` is new (in person, video, phone) |
| `ispostphoned` | `postponed` and `postponements` (a count), plus a history |
| `v_color` | Dropped with the `colors` table (ADR 0009): colours are a front-end concern, and a client can colour by status, mode or activity type |

**Life cycle.** Status and schedule change only by command, each requiring `If-Match`:

- `POST /visits/{id}/check-in`: SCHEDULED to IN_PROGRESS, with an optional location (WGS 84,
  six decimal places).
- `POST /visits/{id}/complete`: SCHEDULED or IN_PROGRESS to COMPLETED, with an optional report.
  Completing without a check-in lets reps log a visit afterwards. Publishes `VisitCompleted`.
- `POST /visits/{id}/postponements`: a SCHEDULED visit gets a new time. This adds a history row
  (from, to, reason, when, who), readable at `GET /visits/{id}/postponements`.
- `POST /visits/{id}/cancel`: SCHEDULED or IN_PROGRESS to CANCELLED, with a reason.
- COMPLETED and CANCELLED are final. The report and other details stay editable through
  `PATCH`. Completed visits cannot be deleted, only deactivated, because they are the record of
  the work. Scheduling publishes `VisitScheduled`.

**Access.** The ownership scope of ADR 0011 applies by lead. The new `FIELDWORK_ACCESS_ALL`
permission (granted to Administrators) opens everything. Attendees also see the visits they
attend, read-only: only the lead's scope can change a visit (others get 403). Deleting needs
ADMIN, SALES_MANAGER, INTEGRATION or the permission. Leads are assigned like owners: yourself,
or your team if you are a manager.

**Opportunities.** `visitId` is back on opportunities. It must be a visit the caller can see,
to the opportunity's account. The pipeline checks it through the new published `VisitLookup`.
The dependency runs from pipeline to fieldwork, never the other way.

**Offline creation.** `POST /visits` accepts a client-chosen `id`, which must be a UUIDv7 so ids
stay time-ordered (ADR 0004). Sending the same id twice gives 409. Together with
`Idempotency-Key` (ADR 0005), retries over a flaky network never create duplicates.

**Change feed.** `GET /visits/changes?since=…` returns the visits the caller can see that
changed since a point in time. It includes deletions as tombstones (`deleted: [{id, deletedAt}]`)
and pages in `(changedAt, id)` order with an opaque cursor.

- A visit's change time is when it was deleted, or else when it was last updated. A plain SQL
  read (`VisitChangeLog`) sees soft-deleted rows, which JPA hides. The
  `visits_changes` index serves it.
- After the last page, the client keeps `nextSince` and sends it as `since` next time.
- A change is stamped when it is made but becomes visible at commit. To avoid missing one that
  commits late, each sync re-reads the 30 seconds before `since`. Clients must therefore apply
  changes by id and version (which the response includes); repeats are harmless.
- Known limit: a visit that leaves the caller's scope (handed to another team, or the caller
  removed as attendee) is not reported as deleted. The client sees a 404 if it asks for that
  visit. A periodic full sync (no `since`) cleans up.

The `ChangeCursor` is in the shared kernel so other modules (accounts, contacts) can offer the
same feed later.

## Consequences

The legacy `account_visits` table and its entity are gone. Only `audit_trail` and `email_logs`
remained; ADR 0015 replaced them. Joining an open visit publishes `VisitAssigned`, and
`VisitAgenda` serves the activity alerts (ADR 0015).

Visit attendees and contacts are element collections on a soft-deleted entity, so Hibernate
soft-deletes their rows too, and their tables carry `deleted_at`. Queries over attendees use a
join in a subquery, not `isMember`, because only a join applies that soft delete.
