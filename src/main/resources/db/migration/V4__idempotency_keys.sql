-- Idempotency-Key support for POST requests (ADR 0005).
--
-- A client sends the same Idempotency-Key when retrying a POST (e.g. a mobile app on a flaky
-- network). The first request claims the key; its response is stored and replayed for retries,
-- so the operation happens at most once. Keys are scoped per caller and expire.
create table idempotency_keys (
    caller            varchar(255)  not null,
    idempotency_key   varchar(255)  not null,
    request_method    varchar(10)   not null,
    request_path      varchar(2048) not null,
    request_hash      char(64)      not null,  -- SHA-256 of method, path and body
    state             varchar(16)   not null check (state in ('IN_PROGRESS', 'COMPLETED')),
    response_status   integer,
    response_type     varchar(255),
    response_location varchar(2048),
    response_body     bytea,
    created_at        timestamptz   not null,
    expires_at        timestamptz   not null,
    primary key (caller, idempotency_key)
);

create index idempotency_keys_expires_at on idempotency_keys (expires_at);
