-- Phase 10 (ADR 0015): the audit log and email notifications replace the last legacy tables.
-- Neither legacy table held data worth keeping (there is no legacy data), so both are dropped.

drop table audit_trail;
drop sequence audit_trail_seq;
drop table email_logs;
drop sequence email_logs_seq;

-- Audit log: one row per change to an aggregate or business event, written in the same
-- database transaction as the change, so a change and its audit entry commit or roll back together.
create table audit_events (
    id              uuid         primary key,              -- UUIDv7: id order is time order
    occurred_at     timestamptz  not null,                 -- legacy log_date
    action          varchar(40)  not null,                 -- legacy type: CREATED, UPDATED, DELETED or a business event
    subject_type    varchar(60)  not null,                 -- what kind of record, e.g. Account
    subject_id      uuid         not null,                 -- legacy trx_id: the record acted on
    subject_version bigint,                                -- the record's version after the change
    actor           varchar(255) not null,                 -- legacy user_id: the token subject, or 'system'
    client_ip       varchar(45),                           -- legacy host_ip
    transaction_id  bigint       not null,                 -- groups the entries of one database transaction
    summary         varchar(255) not null,                 -- legacy description
    details         jsonb                                  -- the business event's data, if any
);
create index audit_events_subject on audit_events (subject_id, id);
create index audit_events_actor on audit_events (actor, id);
create index audit_events_occurred on audit_events (occurred_at, id);

-- Append-only: entries are never changed or deleted by the application.
create function audit_events_append_only() returns trigger language plpgsql as $$
begin
    raise exception 'audit_events is append-only';
end
$$;
create trigger audit_events_append_only before update or delete on audit_events
    for each row execute function audit_events_append_only();

-- Email outbox: messages are queued in the transaction that causes them and sent afterwards,
-- with retries. Each attempt is logged.
create table email_messages (
    id                uuid          primary key,
    kind              varchar(40)   not null,              -- why it was sent, e.g. VISIT_REMINDER
    recipient_user_id uuid          references users (id) on delete set null,
    recipient         varchar(320)  not null,              -- legacy recipient
    subject           varchar(400)  not null,              -- legacy subject
    body              text          not null,              -- legacy content
    dedup_key         varchar(200)  unique,                -- stops the same alert being queued twice
    status            varchar(20)   not null check (status in ('PENDING', 'SENT', 'FAILED')),
    attempts          integer       not null check (attempts >= 0),
    cycle_attempts    integer       not null check (cycle_attempts >= 0),
    next_attempt_at   timestamptz,
    sent_at           timestamptz,
    last_error        varchar(1000),
    created_at        timestamptz   not null,              -- legacy dateadded
    created_by        varchar(255)  not null,
    version           bigint        not null,
    check ((status = 'PENDING') = (next_attempt_at is not null)),
    check ((status = 'SENT') = (sent_at is not null))
);
create index email_messages_due on email_messages (next_attempt_at) where status = 'PENDING';
create index email_messages_recipient on email_messages (recipient_user_id, id);

-- Support the recurring overdue-visit scan.
create index visits_scheduled_end on visits (scheduled_end, id) where deleted_at is null;

create table email_delivery_attempts (
    id            uuid          primary key,
    message_id    uuid          not null references email_messages (id) on delete cascade,
    attempted_at  timestamptz   not null,
    succeeded     boolean       not null,
    response_code varchar(20),                             -- legacy response_code: the SMTP reply code
    response_text varchar(1000)                            -- legacy response_text
);
create index email_delivery_attempts_message on email_delivery_attempts (message_id, attempted_at);

-- Administrators read the audit log and manage outgoing email.
insert into user_group_permissions (group_id, permission)
select id, p from user_groups, (values ('AUDIT_READ'), ('NOTIFICATIONS_MANAGE')) as perms (p)
where code = 'ADMINISTRATORS';
