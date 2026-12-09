-- Pipeline module (ADR 0013), replacing the legacy opportunities, sales and targets tables
-- (ADR 0008). There is no legacy data to keep (ADR 0006).
--
-- Changes from the legacy schema:
--   * amounts are numeric money with a currency (legacy o_amount and s_amount were varchar(20));
--   * probability is an integer 0-100 (legacy o_probability was varchar);
--   * every reference is a foreign key (legacy: bare numbers); legacy sector_id is the industry;
--   * legacy o_descriptionxxx is folded into description; isconverted becomes status (WON);
--   * stage changes are recorded in opportunity_stage_changes;
--   * legacy visit_id (the visit an opportunity came from) returns with the fieldwork module.

drop table opportunities;
drop table sales;
drop table targets;
drop sequence opportunities_seq;
drop sequence sales_seq;
drop sequence targets_seq;

create table opportunities (
    id                  uuid          primary key,
    version             bigint        not null,
    created_at          timestamptz   not null,
    created_by          varchar(255)  not null,
    updated_at          timestamptz   not null,
    updated_by          varchar(255)  not null,
    deleted_at          timestamptz,
    name                varchar(200)  not null check (name <> ''),
    description         varchar(4000),
    next_step           varchar(255),
    account_id          uuid          not null references accounts (id),
    contact_id          uuid          references contacts (id),
    product_id          uuid          references products (id),
    lead_source_id      uuid          references lead_sources (id),
    opportunity_type_id uuid          references opportunity_types (id),
    industry_id         uuid          references industries (id),
    country_id          uuid          references countries (id),
    amount              numeric(19,4) check (amount >= 0),
    currency            varchar(3)    check (currency ~ '^[A-Z]{3}$'),
    probability         integer       not null check (probability between 0 and 100),
    stage_id            uuid          not null references sales_stages (id),
    status              varchar(10)   not null check (status in ('OPEN', 'WON', 'LOST')),
    expected_close_date date,
    closed_at           timestamptz,
    owner_id            uuid          references users (id) on delete set null,
    active              boolean       not null,
    check ((amount is null) = (currency is null)),
    check ((status = 'OPEN') = (closed_at is null)),
    check (status <> 'WON' or (probability = 100 and amount is not null)),
    check (status <> 'LOST' or probability = 0)
);
create index opportunities_owner_id on opportunities (owner_id) where deleted_at is null;
create index opportunities_account_id on opportunities (account_id) where deleted_at is null;
create index opportunities_stage_id on opportunities (stage_id) where deleted_at is null;

-- Append-only history of stage changes; the first row is the stage the opportunity opened in.
create table opportunity_stage_changes (
    id             uuid          primary key,
    opportunity_id uuid          not null references opportunities (id),
    from_stage_id  uuid          references sales_stages (id),
    to_stage_id    uuid          not null references sales_stages (id),
    probability    integer       not null check (probability between 0 and 100),
    note           varchar(1000),
    changed_at     timestamptz   not null,
    changed_by     varchar(255)  not null
);
create index opportunity_stage_changes_opportunity on opportunity_stage_changes (opportunity_id, changed_at);

create table sales (
    id             uuid          primary key,
    version        bigint        not null,
    created_at     timestamptz   not null,
    created_by     varchar(255)  not null,
    updated_at     timestamptz   not null,
    updated_by     varchar(255)  not null,
    deleted_at     timestamptz,
    account_id     uuid          not null references accounts (id),
    product_id     uuid          references products (id),
    opportunity_id uuid          references opportunities (id),
    sold_by        uuid          references users (id) on delete set null,
    sale_date      date          not null,
    amount         numeric(19,4) not null check (amount >= 0),
    currency       varchar(3)    not null check (currency ~ '^[A-Z]{3}$'),
    country_id     uuid          references countries (id),
    details        varchar(4000),
    active         boolean       not null
);
-- A won opportunity produces exactly one sale.
create unique index sales_opportunity_id_key on sales (opportunity_id) where opportunity_id is not null and deleted_at is null;
create index sales_sold_by on sales (sold_by) where deleted_at is null;
create index sales_sale_date on sales (sale_date) where deleted_at is null;

-- Yearly quotas for the company (no country, no user), a country, a user, or a user in a country.
create table targets (
    id          uuid          primary key,
    version     bigint        not null,
    created_at  timestamptz   not null,
    created_by  varchar(255)  not null,
    updated_at  timestamptz   not null,
    updated_by  varchar(255)  not null,
    deleted_at  timestamptz,
    target_year integer       not null check (target_year between 2000 and 2100),
    country_id  uuid          references countries (id),
    user_id     uuid          references users (id) on delete cascade,
    amount      numeric(19,4) not null check (amount > 0),
    currency    varchar(3)    not null check (currency ~ '^[A-Z]{3}$'),
    active      boolean       not null
);
create unique index targets_scope_key on targets (
    target_year,
    coalesce(country_id, '00000000-0000-0000-0000-000000000000'),
    coalesce(user_id, '00000000-0000-0000-0000-000000000000')) where deleted_at is null;

-- Administrators see the whole pipeline and set targets.
insert into user_group_permissions (group_id, permission)
select id, permission from user_groups, (values ('PIPELINE_ACCESS_ALL'), ('TARGETS_MANAGE')) as p(permission)
where code = 'ADMINISTRATORS';
