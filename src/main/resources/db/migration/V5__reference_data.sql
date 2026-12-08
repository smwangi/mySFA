-- Reference data module (ADR 0009), replacing the legacy lookup tables (ADR 0008).
--
-- There is no legacy data to keep (ADR 0006), so the old tables are dropped, not migrated.
-- `colors` is dropped without a replacement: colours are a front-end concern.
--
-- Every list has the same core columns:
--   id           UUIDv7, assigned by the application
--   version      optimistic-locking version, exposed as the ETag
--   created_*, updated_*   audit columns, filled from the caller's token
--   deleted_at   soft delete: deleted rows are hidden from the application
--   code         stable machine key, unique among the rows that are not deleted
--   active       false = retired: still valid on existing records, not offered for new ones

-- Legacy tables and their id sequences.
drop table account_ratings;
drop table account_types;
drop table activity_types;
drop table categories;
drop table colors;
drop table contact_types;
drop table countries;
drop table departments;
drop table industries;
drop table opportunity_sources;
drop table opportunity_types;
drop table regions;
drop table salestages;
drop table visitmodes;
drop sequence account_ratings_seq;
drop sequence account_types_seq;
drop sequence activity_types_seq;
drop sequence categories_seq;
drop sequence contact_types_seq;
drop sequence countries_seq;
drop sequence departments_seq;
drop sequence industries_seq;
drop sequence opportunity_sources_seq;
drop sequence opportunity_types_seq;
drop sequence regions_seq;
drop sequence salestages_seq;
drop sequence visitmodes_seq;

-- How promising an account is.
create table account_ratings (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index account_ratings_code_key on account_ratings (code) where deleted_at is null;

-- What kind of relationship an account represents.
create table account_types (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index account_types_code_key on account_types (code) where deleted_at is null;

-- Kinds of sales activity.
create table activity_types (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index activity_types_code_key on activity_types (code) where deleted_at is null;

-- The role a contact plays at an account.
create table contact_types (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index contact_types_code_key on contact_types (code) where deleted_at is null;

-- Internal departments that staff belong to.
create table departments (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index departments_code_key on departments (code) where deleted_at is null;

-- Industries accounts operate in.
create table industries (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index industries_code_key on industries (code) where deleted_at is null;

-- Where opportunities come from (replaces opportunity_sources).
create table lead_sources (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index lead_sources_code_key on lead_sources (code) where deleted_at is null;

-- Kinds of deal.
create table opportunity_types (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index opportunity_types_code_key on opportunity_types (code) where deleted_at is null;

-- Groupings of catalog products (replaces categories).
create table product_categories (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index product_categories_code_key on product_categories (code) where deleted_at is null;

-- How customer visits happen (replaces visitmodes).
create table visit_modes (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index visit_modes_code_key on visit_modes (code) where deleted_at is null;

-- ISO 3166-1 countries; code is the alpha-2 code. Seeded in full by V6; never created by the API.
create table countries (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z]{2}$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null
);
create unique index countries_code_key on countries (code) where deleted_at is null;

-- Sales regions within a country; the code is unique per country.
create table regions (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null,
    country_id  uuid         not null references countries (id)
);
create unique index regions_country_code_key on regions (country_id, code) where deleted_at is null;
create index regions_country_id on regions (country_id);

-- Pipeline stages. A WON stage always has probability 100 and a LOST stage 0.
create table sales_stages (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    deleted_at  timestamptz,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    active      boolean      not null,
    position    integer      not null check (position >= 1),
    probability integer      not null check (probability between 0 and 100),
    outcome     varchar(10)  not null check (outcome in ('OPEN', 'WON', 'LOST')),
    check (outcome <> 'WON' or probability = 100),
    check (outcome <> 'LOST' or probability = 0)
);
create unique index sales_stages_code_key on sales_stages (code) where deleted_at is null;
