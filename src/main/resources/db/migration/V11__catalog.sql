-- Catalog module (ADR 0012), replacing the legacy products table (ADR 0008). There is no legacy
-- data to keep (ADR 0006).
--
-- Legacy p_category, p_manager and p_owner were bare numbers; they are now foreign keys to the
-- product categories list and to users. New: an optional unique SKU and an optional list price.

drop table products;
drop sequence products_seq;

create table products (
    id                  uuid          primary key,
    version             bigint        not null,
    created_at          timestamptz   not null,
    created_by          varchar(255)  not null,
    updated_at          timestamptz   not null,
    updated_by          varchar(255)  not null,
    deleted_at          timestamptz,
    sku                 varchar(64)   check (sku ~ '^[A-Za-z0-9._/-]+$'),
    name                varchar(450)  not null check (name <> ''),
    description         varchar(2000),
    category_id         uuid          references product_categories (id),
    manager_id          uuid          references users (id) on delete set null,
    owner_id            uuid          references users (id) on delete set null,
    launch_date         date,
    list_price_amount   numeric(19,4) check (list_price_amount >= 0),
    list_price_currency varchar(3)    check (list_price_currency ~ '^[A-Z]{3}$'),
    active              boolean       not null,
    check ((list_price_amount is null) = (list_price_currency is null))
);
create unique index products_sku_key on products (sku) where deleted_at is null and sku is not null;
create index products_category_id on products (category_id) where deleted_at is null;
create index products_lower_name on products (lower(name)) where deleted_at is null;

-- Administrators maintain the catalog.
insert into user_group_permissions (group_id, permission)
select id, 'CATALOG_MANAGE' from user_groups where code = 'ADMINISTRATORS';
