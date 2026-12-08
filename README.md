# mySFA

Sales force automation backend: Spring Boot 4.2, Spring Data JPA (PostgreSQL), Spring AI 2.1 (Ollama).

## Requirements

- JDK 21+
- Maven is not needed: use the included wrapper (`./mvnw`)
- Docker (for local PostgreSQL and Ollama)

## Run locally

```bash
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

Everything has a local-dev default in `src/main/resources/application.yml`. Override with environment variables:

| Variable          | Default                                   |
|-------------------|-------------------------------------------|
| `DB_URL`          | `jdbc:postgresql://localhost:5432/mysfa`  |
| `DB_USERNAME`     | `mysfa`                                   |
| `DB_PASSWORD`     | `mysfa`                                   |
| `DDL_AUTO`        | `update`                                  |
| `OLLAMA_BASE_URL` | `http://localhost:11434`                  |
| `OLLAMA_MODEL`    | `llama3.2`                                |
| `OLLAMA_PULL_MODEL` | `never` (`when_missing` to auto-download) |

## Endpoints

- `GET /visit-mode?active=true` lists visit modes
- `POST /ai/ask` with body `{"question": "..."}` asks the AI assistant
- `GET /actuator/health` returns the health check

## Tests

```bash
./mvnw test
```

Repository/service tests run against in-memory H2; controller tests use MockMvc. No database or Ollama is needed.
