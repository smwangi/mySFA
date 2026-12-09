# 15. Audit log and email notifications

- Status: Accepted
- Date: 2026-12-09

## Context

Two legacy tables were left. `audit_trail` held a free-text description of an action with a type,
a numeric user id, the host IP, a date and a `trx_id`. Nothing wrote to it consistently.
`email_logs` held sent email (recipient, subject, content, date) with the mail server's response
code and text. Nothing queued, retried or decided what to send.

User profiles already carry `activityAlerts`, the legacy setting for alerts about upcoming and
overdue activities, but no alerts existed.

## Decision

### Audit

An `audit` module keeps an append-only log in `audit_events`:

| Legacy `audit_trail` | Now |
|---|---|
| `type` | `action`: `CREATED`, `UPDATED`, `DELETED`, or a business event such as `OPPORTUNITY_WON` |
| `trx_id` | `subjectType` and `subjectId`: the record acted on, plus `subjectVersion` (its ETag after the change). `transactionId` (the PostgreSQL transaction) groups the entries of one request |
| `user_id` | `actor`: the token subject, or `system` for jobs and first sign-in. The API adds `actorId`, the user profile |
| `host_ip` | `clientIp` |
| `description` | `summary`, plus `details`: the business event's data as JSON |
| `log_date` | `occurredAt` |

**Every aggregate change is recorded.** `AggregateRoot` has a JPA entity listener that publishes
`AggregateChanged` (shared kernel) for each insert, update and delete, soft deletes included.
Nothing has to remember to call the audit log, and new modules are covered automatically.

**In the same transaction.** The listener runs while Hibernate flushes, so the audit log writes
with plain JDBC on the transaction's connection (never JPA, which must not be re-entered during
a flush). An entry commits exactly when its change commits; a rolled-back change leaves none.

**Business events** add what a bare update cannot say: `ACCOUNT_REASSIGNED` (previous and new
owner), `OPPORTUNITY_WON` and `OPPORTUNITY_LOST`, `VISIT_ASSIGNED` and `VISIT_COMPLETED`.
`AccountCreated` and `VisitScheduled` repeat a `CREATED` entry, so they are not recorded twice.

**Append-only.** A trigger rejects any `UPDATE` or `DELETE` on `audit_events`. A retention purge,
when one is needed, will be a migration or a DBA task that lifts it deliberately.

`GET /api/v1/audit-events` (ADMIN or the new `AUDIT_READ` permission, granted to Administrators)
filters by subject, actor, action and time, newest first by default.

Sign-ins themselves are not in this log: they happen at the identity provider, whose event log
(Keycloak's "events") records them.

### Notifications

A `notifications` module sends email through an **outbox**:

| Legacy `email_logs` | Now |
|---|---|
| `recipient` | `recipient` (and `recipientUserId`) |
| `subject`, `content` | `subject`, `body` (plain text) |
| `dateadded` | `createdAt`, with `createdBy` |
| `response_code`, `response_text` | One `email_delivery_attempts` row per try: `succeeded`, the SMTP reply code and text |

- **Queued in the causing transaction.** Listeners on business events save the message in the
  same transaction, so an email goes out exactly when its change commits.
- **Sent afterwards.** A dispatcher (every 15 s) claims due messages with
  `FOR UPDATE SKIP LOCKED`, one per transaction, so several app instances can run without sending
  twice. A message is `PENDING`, `SENT` or `FAILED`.
- **Retries.** Connection failures, 4xx replies and authentication errors are retried after 1, 4,
  16 and 64 minutes. A 5xx reply (e.g. unknown mailbox) or the fifth failure marks it `FAILED`.
  Administrators can retry it after fixing the cause.
- `GET /api/v1/notifications/emails` and `POST .../{id}/retry` (ADMIN or the new
  `NOTIFICATIONS_MANAGE` permission). The log holds other people's mail, so nobody else sees it.

**What is sent.** Nobody is told about work they gave themselves.

| Kind | When | To |
|---|---|---|
| `ACCOUNT_ASSIGNED` | An account is created for, or handed to, someone | The new owner |
| `VISIT_ASSIGNED` | Someone is made lead of an open visit, or newly invited to one | Them (new `VisitAssigned` event) |
| `VISIT_REMINDER` | An open visit starts within 24 h | Lead and attendees with `activityAlerts` on |
| `VISIT_OVERDUE` | A visit is still open 1 h after its scheduled end | Lead and attendees with `activityAlerts` on |

Reminders run every 5 minutes. A dedup key (visit, person, scheduled time) sends each alert once;
postponing a visit earns a fresh reminder. The overdue check looks back two days at most, so an
outage never floods inboxes. Fieldwork publishes `VisitAgenda` for this job: unscoped,
documented as for system work only. Customers adds `accountNames` for the same reason. Inactive
users get nothing.

**Configuration.** `spring.mail.*` from `MAIL_HOST`, `MAIL_PORT`, and optionally
`MAIL_USERNAME`/`MAIL_PASSWORD` (from `.env`, never committed). `compose.yaml` runs Mailpit, which
catches all mail locally (inbox on :8025). The mail health check is off: the outbox absorbs a
mail server outage, so it must not mark the API down.

## Consequences

The last legacy tables and the `model` package are gone. Every table now belongs to a module.

Every aggregate write adds an audit row in the same transaction: a small cost on each write.
Bulk JPQL updates (such as the user's `lastSeenAt`) bypass entity listeners and are not audited;
that is intended for bookkeeping, and any business change must go through an aggregate.

Message wording is in code (`EmailComposer`), in English, with times in one configured zone
(`NOTIFICATIONS_TIME_ZONE`, default UTC). Per-user time zones and languages, and other channels
(push notifications to the mobile app), can be added behind the same outbox.
