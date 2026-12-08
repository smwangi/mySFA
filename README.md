# mySFA

Sales force automation backend: Spring Boot 4.2, Spring Data JPA (PostgreSQL), Spring AI 2.1 (Ollama).

## Requirements

- JDK 21+
- Maven is not needed: use the included wrapper (`./mvnw`)
- Docker (for local PostgreSQL and Ollama)

## Run locally

```bash
cp .env.example .env            # first time only: then set DB_PASSWORD in .env
docker compose up -d postgres   # PostgreSQL on :5432
./mvnw spring-boot:run
```

Ollama is optional. Without it everything works except `POST /ai/ask`, which returns 503.
To enable the AI endpoint:

```bash
docker compose up -d                                # also starts Ollama on :11434
OLLAMA_PULL_MODEL=when_missing ./mvnw spring-boot:run   # downloads llama3.2 on first start
```

## Configuration

Secrets are never committed. Create your local `.env` from the template and set a password:

```bash
cp .env.example .env
# then edit .env and set DB_PASSWORD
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

## Database migrations

[Flyway](https://documentation.red-gate.com/flyway) manages the schema. Migrations live in
`src/main/resources/db/migration` and run automatically at startup. Hibernate runs with
`ddl-auto=validate`, so it never changes the schema itself: the app refuses to start if the
entities and the tables disagree.

To change the schema, add a new file such as `V2__add_contact_phone.sql` alongside the entity
change. Never edit a migration that has already run.

## Endpoints

### Reference data (CRUD)

Every resource below supports the same five operations:

| Method | Path              | Result                                                           |
|--------|-------------------|------------------------------------------------------------------|
| `GET`  | `/{resource}`     | All rows. Add `?active=true` or `?active=false` to filter.       |
| `GET`  | `/{resource}/{id}`| One row, or 404                                                  |
| `POST` | `/{resource}`     | Creates a row; the database assigns the id. 201 with `Location`. |
| `PUT`  | `/{resource}/{id}`| Replaces the row (send the full object), or 404                  |
| `DELETE` | `/{resource}/{id}`| Soft delete, 204. 404 if missing or already deleted.           |

Deletes are soft: the row stays in the database with `deleted_at` set and is hidden from every
read. There is no API to undelete yet; restore a row by clearing `deleted_at` in the database.

Resources: `account-types`, `activity-types`, `countries`, `industries`, `lead-sources`,
`opportunities`, `product-categories`, `regions`, `roles`, `sales-stages`, `system-menus`,
`system-modules`, `visit-modes`.

Errors use `application/problem+json`. A validation failure lists each invalid field:

```json
{"status": 400, "detail": "Validation failed", "errors": {"cName": "must not be null"}}
```

Users are deliberately not exposed yet: they hold password hashes and need their own endpoints.

### Other

- `POST /ai/ask` with body `{"question": "..."}` asks the AI assistant
- `GET /actuator/health` returns the health check

## Tests

```bash
./mvnw test
```

Repository/service tests run against in-memory H2; controller tests use MockMvc. No database or Ollama is needed.
