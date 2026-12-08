-- Customers module (ADR 0011), replacing the legacy accounts and contacts tables (ADR 0008).
-- There is no legacy data to keep (ADR 0006).
--
-- Changes from the legacy schema:
--   * real foreign keys to reference data and to the owning user (legacy: bare numbers);
--   * structured physical and postal addresses; the legacy county_id_fk (which had no table)
--     becomes the address's county;
--   * contact emails and phone numbers are rows of their own (legacy: comma-packed strings).

drop table contacts;
drop table accounts;
drop sequence contacts_seq;
drop sequence accounts_seq;

create table accounts (
    id                   uuid          primary key,
    version              bigint        not null,
    created_at           timestamptz   not null,
    created_by           varchar(255)  not null,
    updated_at           timestamptz   not null,
    updated_by           varchar(255)  not null,
    deleted_at           timestamptz,
    name                 varchar(200)  not null check (name <> ''),
    account_type_id      uuid          references account_types (id),
    industry_id          uuid          references industries (id),
    rating_id            uuid          references account_ratings (id),
    website              varchar(255),
    email                varchar(254),
    phone                varchar(32),
    description          varchar(2000),
    physical_line1       varchar(200),
    physical_line2       varchar(200),
    physical_city        varchar(100),
    physical_county      varchar(100),
    physical_postal_code varchar(20),
    postal_line1         varchar(200),
    postal_line2         varchar(200),
    postal_city          varchar(100),
    postal_county        varchar(100),
    postal_postal_code   varchar(20),
    country_id           uuid          references countries (id),
    region_id            uuid          references regions (id),
    owner_id             uuid          references users (id) on delete set null,
    active               boolean       not null,
    check (region_id is null or country_id is not null)
);
-- Scoped lists filter by owner; name search is case-insensitive.
create index accounts_owner_id on accounts (owner_id) where deleted_at is null;
create index accounts_lower_name on accounts (lower(name)) where deleted_at is null;

create table contacts (
    id              uuid          primary key,
    version         bigint        not null,
    created_at      timestamptz   not null,
    created_by      varchar(255)  not null,
    updated_at      timestamptz   not null,
    updated_by      varchar(255)  not null,
    deleted_at      timestamptz,
    account_id      uuid          not null references accounts (id),
    first_name      varchar(100)  not null check (first_name <> ''),
    last_name       varchar(100),
    job_title       varchar(100),
    contact_type_id uuid          references contact_types (id),
    active          boolean       not null
);
create index contacts_account_id on contacts (account_id) where deleted_at is null;

-- Part of the contact aggregate: replaced through the contact, never on their own.
create table contact_emails (
    id         uuid         primary key,
    version    bigint       not null,
    contact_id uuid         not null references contacts (id) on delete cascade,
    address    varchar(254) not null check (address = lower(address) and address like '%@%'),
    label      varchar(10)  not null check (label in ('WORK', 'MOBILE', 'HOME', 'OTHER')),
    is_primary boolean      not null,
    position   integer      not null check (position >= 1),
    unique (contact_id, address)
);

create table contact_phones (
    id         uuid         primary key,
    version    bigint       not null,
    contact_id uuid         not null references contacts (id) on delete cascade,
    number     varchar(32)  not null check (number <> ''),
    label      varchar(10)  not null check (label in ('WORK', 'MOBILE', 'HOME', 'OTHER')),
    is_primary boolean      not null,
    position   integer      not null check (position >= 1)
);
create index contact_phones_contact_id on contact_phones (contact_id);

-- Administrators may see and change every account.
insert into user_group_permissions (group_id, permission)
select id, 'CUSTOMERS_ACCESS_ALL' from user_groups where code = 'ADMINISTRATORS';
