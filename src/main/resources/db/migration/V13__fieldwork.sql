-- Fieldwork module (ADR 0014), replacing the legacy account_visits table (ADR 0008). There is
-- no legacy data to keep (ADR 0006).
--
-- Where the legacy columns went:
--   account_id_fk      -> account_id (foreign key)
--   visitreason        -> reason
--   visitdescription   -> description
--   startdate, enddate -> scheduled_start, scheduled_end (timestamptz)
--   visitlead          -> lead_id (the visit's owner, for data scoping)
--   visitothers        -> visit_attendees (other staff; legacy: ids packed into a string)
--   present            -> visit_contacts (the account's contacts who took part; legacy: free text)
--   updates            -> notes (the visit report)
--   activity_status    -> activity_type_id (reference list); visit_mode_id is new
--   ispostphoned       -> postponements (a count) plus visit_postponements (the history)
--   addedby/dateadded, isactive, deleted_at -> audit columns, active, deleted_at
--   v_color            -> dropped with the colors table (V5): colours are a front-end concern
-- New: status with check-in, completion and cancellation times, and the check-in location.
--
-- Collection tables carry deleted_at because Hibernate soft-deletes their rows with the visit.

drop table account_visits;
drop sequence account_visits_seq;

create table visits (
    id                  uuid           primary key,
    version             bigint         not null,
    created_at          timestamptz    not null,
    created_by          varchar(255)   not null,
    updated_at          timestamptz    not null,
    updated_by          varchar(255)   not null,
    deleted_at          timestamptz,
    account_id          uuid           not null references accounts (id),
    reason              varchar(255)   not null check (reason <> ''),
    description         varchar(4000),
    notes               varchar(10000),
    activity_type_id    uuid           references activity_types (id),
    visit_mode_id       uuid           references visit_modes (id),
    lead_id             uuid           references users (id) on delete set null,
    scheduled_start     timestamptz    not null,
    scheduled_end       timestamptz    not null,
    status              varchar(12)    not null check (status in ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    postponements       integer        not null check (postponements >= 0),
    checked_in_at       timestamptz,
    check_in_latitude   numeric(9,6)   check (check_in_latitude between -90 and 90),
    check_in_longitude  numeric(9,6)   check (check_in_longitude between -180 and 180),
    completed_at        timestamptz,
    cancelled_at        timestamptz,
    cancel_reason       varchar(1000),
    active              boolean        not null,
    check (scheduled_end > scheduled_start),
    check ((check_in_latitude is null) = (check_in_longitude is null)),
    check (check_in_latitude is null or checked_in_at is not null),
    check ((status = 'COMPLETED') = (completed_at is not null)),
    check ((status = 'CANCELLED') = (cancelled_at is not null)),
    check (status <> 'IN_PROGRESS' or checked_in_at is not null)
);
create index visits_lead_id on visits (lead_id) where deleted_at is null;
create index visits_account_id on visits (account_id) where deleted_at is null;
create index visits_scheduled_start on visits (scheduled_start) where deleted_at is null;
-- Mobile sync reads changes (including deletions) in (changed_at, id) order.
create index visits_changes on visits ((coalesce(deleted_at, updated_at)), id);

create table visit_attendees (
    visit_id   uuid        not null references visits (id),
    user_id    uuid        not null references users (id) on delete cascade,
    deleted_at timestamptz
);
create unique index visit_attendees_key on visit_attendees (visit_id, user_id) where deleted_at is null;
create index visit_attendees_user_id on visit_attendees (user_id) where deleted_at is null;

create table visit_contacts (
    visit_id   uuid        not null references visits (id),
    contact_id uuid        not null references contacts (id),
    deleted_at timestamptz
);
create unique index visit_contacts_key on visit_contacts (visit_id, contact_id) where deleted_at is null;

-- Append-only history of reschedules.
create table visit_postponements (
    id              uuid          primary key,
    visit_id        uuid          not null references visits (id),
    from_start      timestamptz   not null,
    from_end        timestamptz   not null,
    to_start        timestamptz   not null,
    to_end          timestamptz   not null,
    reason          varchar(1000),
    postponed_at    timestamptz   not null,
    postponed_by    varchar(255)  not null
);
create index visit_postponements_visit on visit_postponements (visit_id, postponed_at);

-- The visit an opportunity came from (legacy opportunities.visit_id).
alter table opportunities add column visit_id uuid references visits (id);
create index opportunities_visit_id on opportunities (visit_id) where visit_id is not null and deleted_at is null;

-- Administrators see every visit.
insert into user_group_permissions (group_id, permission)
select id, 'FIELDWORK_ACCESS_ALL' from user_groups where code = 'ADMINISTRATORS';
