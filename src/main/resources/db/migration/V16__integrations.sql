-- Integrations module (ADR 0017): the registry of machine clients and their outbound webhooks.

-- A third-party system allowed to call the API. The identity provider authenticates it (client
-- credentials, INTEGRATION role); mySFA decides whether it is let in.
create table integration_clients (
    id            uuid           primary key,
    version       bigint         not null,
    created_at    timestamptz    not null,
    created_by    varchar(255)   not null,
    updated_at    timestamptz    not null,
    updated_by    varchar(255)   not null,
    client_id     varchar(255)   not null unique check (client_id <> ''), -- the identity provider's client id
    name          varchar(200)   not null check (name <> ''),
    description   varchar(2000),
    contact_email varchar(320),                                          -- who to tell when deliveries fail
    active        boolean        not null,
    last_seen_at  timestamptz
);

-- Where a client wants to hear about events, and the secret its deliveries are signed with.
create table webhook_subscriptions (
    id                        uuid           primary key,
    version                   bigint         not null,
    created_at                timestamptz    not null,
    created_by                varchar(255)   not null,
    updated_at                timestamptz    not null,
    updated_by                varchar(255)   not null,
    client_id                 uuid           not null references integration_clients (id) on delete cascade,
    url                       varchar(2000)  not null,
    description               varchar(500),
    secret                    varchar(100)   not null,
    previous_secret           varchar(100),
    previous_secret_expires_at timestamptz,
    active                    boolean        not null,
    disabled_reason           varchar(500),
    check ((previous_secret is null) = (previous_secret_expires_at is null))
);
create index webhook_subscriptions_client on webhook_subscriptions (client_id, id);

create table webhook_subscription_events (
    subscription_id uuid        not null references webhook_subscriptions (id) on delete cascade,
    event_type      varchar(60) not null,
    primary key (subscription_id, event_type)
);
create index webhook_subscription_events_type on webhook_subscription_events (event_type);

-- The outbox: one row per event and subscription, written in the transaction of the change.
create table webhook_deliveries (
    id               uuid           primary key,              -- sent as webhook-id
    subscription_id  uuid           not null references webhook_subscriptions (id) on delete cascade,
    event_id         uuid           not null,                 -- the same for every subscription
    event_type       varchar(60)    not null,
    payload          text           not null,
    status           varchar(20)    not null check (status in ('PENDING', 'DELIVERED', 'FAILED')),
    attempts         integer        not null check (attempts >= 0),
    cycle_attempts   integer        not null check (cycle_attempts >= 0),
    next_attempt_at  timestamptz,
    delivered_at     timestamptz,
    last_error       varchar(1000),
    created_at       timestamptz    not null,
    version          bigint         not null,
    check ((status = 'PENDING') = (next_attempt_at is not null)),
    check ((status = 'DELIVERED') = (delivered_at is not null))
);
create index webhook_deliveries_due on webhook_deliveries (next_attempt_at) where status = 'PENDING';
create index webhook_deliveries_subscription on webhook_deliveries (subscription_id, id);
create index webhook_deliveries_created on webhook_deliveries (created_at);

create table webhook_delivery_attempts (
    id            uuid          primary key,
    delivery_id   uuid          not null references webhook_deliveries (id) on delete cascade,
    attempted_at  timestamptz   not null,
    succeeded     boolean       not null,
    status_code   integer,                                  -- the receiver's HTTP status, if it answered
    duration_ms   integer       not null,
    response      varchar(1000)                             -- the start of its answer, or the network error
);
create index webhook_delivery_attempts_delivery on webhook_delivery_attempts (delivery_id, attempted_at);

-- Administrators onboard integrations.
insert into user_group_permissions (group_id, permission)
select id, 'INTEGRATIONS_MANAGE' from user_groups where code = 'ADMINISTRATORS';
