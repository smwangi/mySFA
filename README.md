# mySFA

[![CI](https://github.com/smwangi/mySFA/actions/workflows/ci.yml/badge.svg)](https://github.com/smwangi/mySFA/actions/workflows/ci.yml)

Sales force automation backend: Spring Boot 4.2, Spring Data JPA (PostgreSQL), Spring AI 2.1 (Ollama).

## Requirements

- JDK 21+
- Maven is not needed: use the included wrapper (`./mvnw`)
- Docker (for local PostgreSQL and Ollama)

## Run locally

```bash
cp .env.example .env                     # first time only: then fill in the empty values
docker compose up -d postgres keycloak mailpit   # PostgreSQL :5432, Keycloak :8180, Mailpit :1025
./mvnw spring-boot:run
```

Email the app sends lands in Mailpit, never in real inboxes: read it at http://localhost:8025.

Ollama is optional. Without it everything works except the assistant, which returns 503.
To enable the assistant:

```bash
docker compose up -d                                # also starts Ollama on :11434
OLLAMA_PULL_MODEL=when_missing ./mvnw spring-boot:run   # downloads llama3.2 on first start
```

## Configuration

Secrets are never committed. Create your local `.env` from the template and set a password:

```bash
cp .env.example .env
# then edit .env and set DB_PASSWORD and the three KEYCLOAK_* secrets
```

`.env` is git-ignored. Both Docker Compose and the app read it; real environment variables
override it, which is how deployments should supply credentials.

| Variable            | Required | Default                                   |
|---------------------|----------|-------------------------------------------|
| `DB_USERNAME`       | yes      | none                                      |
| `DB_PASSWORD`       | yes      | none                                      |
| `DB_NAME`           | no       | `mysfa` (Docker Compose only)             |
| `DB_URL`            | no       | `jdbc:postgresql://localhost:5432/mysfa`  |
| `OLLAMA_BASE_URL`   | no       | `http://localhost:11434`                  |
| `OLLAMA_MODEL`      | no       | `llama3.2`                                |
| `OLLAMA_PULL_MODEL` | no       | `never` (`when_missing` to auto-download) |
| `KEYCLOAK_ADMIN_PASSWORD` | yes (compose) | none: Keycloak admin console login  |
| `KEYCLOAK_DEV_USER_PASSWORD` | yes (compose) | none: password of the dev users  |
| `KEYCLOAK_INTEGRATION_CLIENT_SECRET` | yes (compose) | none: example integration client |
| `OIDC_ISSUER_URI`   | no       | `http://localhost:8180/realms/mysfa`      |
| `OIDC_AUDIENCE`     | no       | `mysfa-api`                               |
| `CORS_ALLOWED_ORIGINS` | no    | `http://localhost:3000,http://localhost:5173` |
| `API_DOCS_ENABLED`  | no       | `false` (set `true` for development)      |
| `AI_RATE_LIMIT_PER_MINUTE` | no | `10` requests per user                   |
| `MAIL_HOST`, `MAIL_PORT` | no | `localhost`, `1025` (Mailpit)              |
| `MAIL_FROM`         | no       | `mysfa@localhost`                         |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | no | none: only for an SMTP server that needs a login |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | no | `false`                          |
| `NOTIFICATIONS_TIME_ZONE` | no | `UTC`: how times are written in email    |
| `NOTIFICATIONS_JOBS_ENABLED` | no | `true`: sending and activity alerts    |

## Security

Every endpoint needs a JWT access token from the OpenID Connect provider, except `/` and
`/actuator/health`. Locally that provider is Keycloak (`compose.yaml`), which imports
`keycloak/realm/mysfa-realm.json` with these dev users, all sharing `KEYCLOAK_DEV_USER_PASSWORD`:

| User | Role | May |
|---|---|---|
| `admin@mysfa.local` | `ADMIN` | everything: users, groups, navigation, reference data, operations endpoints |
| `manager@mysfa.local` | `SALES_MANAGER` | their profile and navigation, read reference data, use the AI assistant |
| `rep@mysfa.local` | `SALES_REP` | their profile and navigation, read reference data, use the AI assistant |
| client `mysfa-integration` | `INTEGRATION` | accounts, contacts, products, pipeline and visits, its own webhooks (client credentials; no profile, no AI assistant). Refused until registered in mySFA (see Integrations) |

Keycloak only authenticates. Within mySFA, **user groups** grant extra permissions
(`REFERENCE_DATA_MANAGE`, `USERS_MANAGE`, `NAVIGATION_MANAGE`, `CUSTOMERS_ACCESS_ALL`,
`CATALOG_MANAGE`, `PIPELINE_ACCESS_ALL`, `TARGETS_MANAGE`, `FIELDWORK_ACCESS_ALL`, `AUDIT_READ`,
`NOTIFICATIONS_MANAGE`, `INTEGRATIONS_MANAGE`) on top of the token's roles, and
an admin can **deactivate** a user, which blocks them even though Keycloak still lets them sign
in. See [ADR 0010](docs/adr/0010-identity-and-access.md).

Get a token and call the API:

```bash
set -a; . ./.env; set +a
TOKEN=$(curl -s http://localhost:8180/realms/mysfa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=mysfa-dev-cli \
  -d username=rep@mysfa.local --data-urlencode "password=$KEYCLOAK_DEV_USER_PASSWORD" | jq -r .access_token)
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/me
```

`mysfa-dev-cli` (password grant) exists only for local development. Real clients use the
authorization code flow with PKCE (`mysfa-web`, `mysfa-mobile`) or client credentials
(integrations). With `API_DOCS_ENABLED=true`, Swagger UI's **Authorize** button accepts a token.

Errors are `application/problem+json`: 401 without a valid token (or for a deactivated user or
an unregistered or deactivated integration client),
403 when neither the role nor a group permission allows it, 429 when the AI assistant's per-user rate limit is hit (with `Retry-After`).
The design is recorded in [ADR 0003](docs/adr/0003-authentication-external-identity-provider.md).

## Database migrations

[Flyway](https://documentation.red-gate.com/flyway) manages the schema. Migrations live in
`src/main/resources/db/migration` and run automatically at startup. Hibernate runs with
`ddl-auto=validate`, so it never changes the schema itself: the app refuses to start if the
entities and the tables disagree.

To change the schema, add a new file such as `V2__add_contact_phone.sql` alongside the entity
change. Never edit a migration that has already run.

## Endpoints

### Reference data

Lookup lists that other records pick values from. Every role can read them; only `ADMIN` can
change them. Defaults (and all ISO 3166-1 countries) are seeded by migration. The design is in
[ADR 0009](docs/adr/0009-reference-data.md).

Lists under `/api/v1/`: `account-ratings`, `account-types`, `activity-types`, `contact-types`,
`countries`, `departments`, `industries`, `lead-sources`, `opportunity-types`,
`product-categories`, `regions`, `sales-stages`, `visit-modes`.

| Method | Path | Result |
|---|---|---|
| `GET` | `/api/v1/{list}?active=&limit=&cursor=` | `{"items": [...], "nextCursor": "..."}` in creation order, up to 100 per page |
| `GET` | `/api/v1/{list}/{id}` | One item, with an `ETag` |
| `POST` | `/api/v1/{list}` | Creates an item: 201 with `Location` and `ETag`. Accepts `Idempotency-Key` |
| `PATCH` | `/api/v1/{list}/{id}` | JSON Merge Patch (`application/merge-patch+json`) with `If-Match` |
| `DELETE` | `/api/v1/{list}/{id}` | Soft delete with `If-Match`: 204 |

An item has a `code` (a stable key such as `RETAIL`, unique in its list and never changed), a
`name`, an optional `description` and `active`. To stop using a value, set `active` to `false`
rather than deleting it. Some lists differ:

- **Countries** are the fixed ISO list: rename or retire them, but no `POST` or `DELETE`.
- **Regions** belong to a country (`countryId`, filter with `?countryId=`); codes are unique per country.
- **Sales stages** add `position`, `probability` and `outcome` (`OPEN`, `WON`, `LOST`, fixed once created).

```bash
curl -X PATCH http://localhost:8080/api/v1/industries/$ID \
  -H "Authorization: Bearer $TOKEN" -H 'If-Match: "0"' \
  -H 'Content-Type: application/merge-patch+json' -d '{"active": false}'
```

Errors use `application/problem+json` with a stable `code`; see the
[error catalog](docs/api/problems.md).

### Customers

Accounts (the organisations you sell to) and their contacts. **Everyone sees only their
scope**: reps their own accounts, managers their own and their team's (everyone who reports to
them), and admins, integrations and holders of `CUSTOMERS_ACCESS_ALL` everything. Anything else
is 404. See [ADR 0011](docs/adr/0011-customers-and-data-scoping.md).

| Path | What |
|---|---|
| `/api/v1/accounts` | List (`?name=`, `ownerId`, `accountTypeId`, `industryId`, `countryId`, `regionId`, `active`), get, create, patch, delete |
| `/api/v1/accounts/{id}/contacts` | List an account's contacts, or add one |
| `/api/v1/contacts` | List (`?accountId=`, `name`, `active`), get, patch, delete |

An account has a classification (account type, industry, rating), website, email, phone,
description, physical and postal addresses (with county), country and region, and an
`ownerId`. New accounts belong to their creator; managers can reassign within their team. Reps
deactivate accounts; managers and admins can delete them, which deletes the contacts too.

A contact has any number of emails and phone numbers, each with a `label` (`WORK`, `MOBILE`,
`HOME`, `OTHER`) and at most one `primary`:

```json
{"firstName": "Wanjiru", "lastName": "Kamau", "jobTitle": "Buyer",
 "emails": [{"address": "w.kamau@example.com"}],
 "phones": [{"number": "+254 712 345678", "label": "MOBILE", "primary": true}]}
```

### Catalog

`/api/v1/products`: the products you sell. Everyone can read the catalog (filter with `?name=`,
`sku`, `categoryId`, `managerId`, `ownerId`, `active`); changing it needs `ADMIN` or
`CATALOG_MANAGE`. A product has an optional unique `sku`, a name and description, a category, a
product manager and owner (users), a `launchDate` and an optional `listPrice`. Retire products
with `active: false`. See [ADR 0012](docs/adr/0012-catalog.md).

Money is always `{"amount": "1500.00", "currency": "KES"}`: the amount is a decimal string, so
clients never round it through a floating-point number.

### Pipeline

Opportunities, the sales they produce, and targets. Opportunities and sales are scoped like
accounts (by owner and seller); `PIPELINE_ACCESS_ALL` opens everything. See
[ADR 0013](docs/adr/0013-pipeline.md).

| Path | What |
|---|---|
| `/api/v1/opportunities` | List (`?name=`, `status`, `stageId`, `ownerId`, `accountId`, `productId`, `visitId`, `closingFrom`, `closingTo`), get, open, patch, delete |
| `POST /api/v1/opportunities/{id}/stage-transitions` | Move to a stage: `{"stageId": "...", "probability": 40, "note": "..."}` with `If-Match` |
| `GET /api/v1/opportunities/{id}/stage-transitions` | The stage history, oldest first |
| `/api/v1/sales` | List (`?accountId=`, `productId`, `soldBy`, `opportunityId`, `from`, `to`), get, record, patch, delete |
| `/api/v1/targets` | Yearly quotas for the company, a country and/or a person; setting them needs `ADMIN` or `TARGETS_MANAGE` |
| `GET /api/v1/targets/{id}/attainment` | Sales so far against the target, in its currency |

The stage changes only by transition. Winning needs an amount, records the sale automatically
and is final. Lost deals can be reopened. Reps can't delete opportunities or sales; managers
and admins can, except won deals and their sales, which are deactivated instead.

### Fieldwork

Visits to accounts, scoped by lead like accounts; attendees can also see, but not change, the
visits they attend. `FIELDWORK_ACCESS_ALL` opens everything. See
[ADR 0014](docs/adr/0014-fieldwork-and-mobile-sync.md).

| Path | What |
|---|---|
| `/api/v1/visits` | List (`?accountId=`, `leadId`, `attendeeId`, `status`, `from`, `to`, `active`), get, schedule, patch, delete |
| `POST /api/v1/visits/{id}/check-in` | Arrive, optionally with `{"location": {"latitude": .., "longitude": ..}}` |
| `POST /api/v1/visits/{id}/complete` | Finish, optionally with `{"report": "..."}` |
| `POST /api/v1/visits/{id}/postponements` | Move to a new time: `{"scheduledStart": .., "scheduledEnd": .., "reason": ".."}` |
| `GET /api/v1/visits/{id}/postponements` | The postponement history, oldest first |
| `POST /api/v1/visits/{id}/cancel` | Cancel, optionally with `{"reason": "..."}` |
| `GET /api/v1/visits/changes?since=` | Sync feed for the mobile app: changed visits and deletions, paged with `cursor` |

The commands need `If-Match`. Completed and cancelled visits are final; completed ones can be
deactivated but not deleted. Mobile clients may choose the id of a new visit (a UUIDv7), so
they can create visits offline.

### Audit and notifications

See [ADR 0015](docs/adr/0015-audit-and-notifications.md).

| Path | Who | What |
|---|---|---|
| `GET /api/v1/audit-events` | ADMIN or `AUDIT_READ` | Every change to every record: who (`actor`, `actorId`), when, from where (`clientIp`), the record and its version, and business events such as `OPPORTUNITY_WON`. Filters: `subjectType`, `subjectId`, `actorId`, `action`, `from`, `to`; `order=NEWEST` (default) or `OLDEST` |
| `GET /api/v1/notifications/emails` | ADMIN or `NOTIFICATIONS_MANAGE` | Outgoing email (`?status=`, `kind`, `recipientUserId`, `recipient`) |
| `GET /api/v1/notifications/emails/{id}` | ADMIN or `NOTIFICATIONS_MANAGE` | One message with its body and every delivery attempt (SMTP reply code and text) |
| `POST /api/v1/notifications/emails/{id}/retry` | ADMIN or `NOTIFICATIONS_MANAGE` | Send a `FAILED` message again |

The audit log is written in the same transaction as each change and cannot be edited. Email is
sent through an outbox with retries. People are emailed when an account or visit is given to them
by someone else, and (if their `activityAlerts` setting is on) 24 hours before a visit and when a
visit is still open an hour after its scheduled end.

### Assistant

Ask about your accounts, contacts, pipeline and visits in plain words, and have visits scheduled
or logged. The assistant acts as you, so it sees only what you can see. Anything that changes data
waits for your confirmation. Staff only; rate limited per user. See
[ADR 0016](docs/adr/0016-assistant.md).

| Path | What |
|---|---|
| `POST /api/v1/assistant/conversations` | Start a conversation: `{"question": "..."}` |
| `POST /api/v1/assistant/conversations/{id}/messages` | Ask a follow-up |
| `POST /api/v1/assistant/conversations/{id}/decisions` | Allow or decline proposed actions: `{"decisions": [{"actionId": "..", "allow": true}]}` |
| `GET /api/v1/assistant/conversations` | Your conversations |
| `GET /api/v1/assistant/conversations/{id}` | Questions, answers and actions taken |
| `DELETE /api/v1/assistant/conversations/{id}` | Delete one |

Each reply has the `answer` and the `actions` the assistant took (`DONE`, `DECLINED`) or wants to
take (`AWAITING_CONFIRMATION`, with the arguments). While actions await a decision, new questions
get 422 (`actions-awaiting-decision`).

### Integrations

Third-party systems call the API with client credentials and hear about changes through signed
webhooks. See [ADR 0017](docs/adr/0017-integrations.md).

**Onboarding a client** takes two steps:

1. Create it in the identity provider: client credentials, with the `INTEGRATION` role on its
   service account. The dev realm already has `mysfa-integration`.
2. Register its client id in mySFA. Until then its tokens are refused with 401.

```bash
curl -X POST -H "Authorization: Bearer $ADMIN_TOKEN" -H 'Content-Type: application/json' \
  -d '{"clientId":"mysfa-integration","name":"Example integration","contactEmail":"ops@example.com"}' \
  http://localhost:8080/api/v1/integration-clients
```

| Path | Who | What |
|---|---|---|
| `/api/v1/integration-clients` | ADMIN or `INTEGRATIONS_MANAGE` | Register, describe and switch off (`active: false`) machine clients; `lastSeenAt` shows when each last called |
| `GET /api/v1/webhooks/event-types` | clients, ADMIN, `INTEGRATIONS_MANAGE` | What webhooks can report, e.g. `account.created`, `opportunity.won`, `visit.completed` |
| `/api/v1/webhooks` | clients (their own), ADMIN, `INTEGRATIONS_MANAGE` (all) | Create (`{"url", "events": [...]}`; admins add `integrationClientId`), list, change, delete. Creating returns the signing `secret` once |
| `POST /api/v1/webhooks/{id}/secret-rotations` | same | New secret (shown once); the old one keeps signing for 24 hours |
| `POST /api/v1/webhooks/{id}/pings` | same | Queue a `webhook.ping` test delivery |
| `GET /api/v1/webhooks/{id}/deliveries` | same | Delivery log (`?status=`, `eventType`); `/{deliveryId}` adds the payload and every attempt |
| `POST /api/v1/webhooks/{id}/deliveries/{deliveryId}/redeliveries` | same | Send a delivery again (same `webhook-id`) |

Each delivery is a `POST` with a JSON body like
`{"id": "...", "type": "account.created", "timestamp": "...", "data": {"id": "...", "version": 0, "href": "/api/v1/accounts/..."}}`.
It is signed the [Standard Webhooks](https://www.standardwebhooks.com) way (`webhook-id`,
`webhook-timestamp`, `webhook-signature`), so receivers can verify it with the reference
libraries. Read the record from `href` with the client's own token.

Delivery is at least once and unordered. Anything but 2xx is retried for about a day and a half.
410 Gone switches the webhook off. Receiver URLs must be public https endpoints; for a test
receiver on your machine, set `WEBHOOKS_ALLOW_HTTP=true` and `WEBHOOKS_ALLOW_PRIVATE_NETWORKS=true`
in `.env` (development only).

### Identity and access

| Path | Who | What |
|---|---|---|
| `GET /api/v1/me` | staff | Your profile, roles, permissions and groups. The first call links your pre-registered profile (matched by verified email) or creates one |
| `PATCH /api/v1/me` | staff | Change your phone, photo URL or activity alerts |
| `GET /api/v1/me/navigation` | staff | The navigation modules and menus you see, in order |
| `/api/v1/users` | ADMIN or `USERS_MANAGE` | Staff directory: pre-register, edit, deactivate (`active: false`). Only never-used registrations can be deleted |
| `/api/v1/user-groups` | ADMIN or `USERS_MANAGE` | Groups, their country and the permissions they grant |
| `GET /api/v1/permissions` | ADMIN or `USERS_MANAGE` | The permission catalog |
| `/api/v1/navigation/modules`, `/api/v1/navigation/menus` | ADMIN or `NAVIGATION_MANAGE` | Navigation: name, icon, client path, order, country, and the groups that see each entry |

The collections follow the same conventions as reference data: cursor pagination, `ETag` and
`If-Match`, JSON Merge Patch, `Idempotency-Key`. Without `ADMIN`, you can only grant
permissions you hold yourself. Default groups (`ADMINISTRATORS`, `SALES_MANAGERS`, `SALES_REPS`)
and a default navigation tree are seeded; add people to groups after they first sign in, or
when you pre-register them.

### Other

- `GET /swagger-ui.html` serves interactive API docs; `GET /v3/api-docs` returns the OpenAPI document

- `GET /actuator/health` returns the health check

## Tests

```bash
./mvnw test
```

Tests need Docker: persistence and application tests start a real PostgreSQL with
[Testcontainers](https://testcontainers.com/). Ollama is not needed.

If you use **OrbStack** and `/var/run/docker.sock` does not exist, point Testcontainers at
OrbStack's socket first:

```bash
export DOCKER_HOST=unix://$HOME/.orbstack/run/docker.sock
```

The build also verifies the architecture: Spring Modulith checks module boundaries
(`ModularityTests`, which writes diagrams to `target/spring-modulith-docs`), and ArchUnit checks
coding rules (`ArchitectureTests`). CI runs `./mvnw verify` on every push and pull request.

## Architecture

mySFA is moving to a domain-driven modular monolith. The decisions and their reasons are recorded
as [Architecture Decision Records](docs/adr/README.md).
