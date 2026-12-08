-- Identity and access module (ADR 0010), replacing the legacy users, usergroups,
-- system_modules and system_menus tables (ADR 0008). There is no legacy data to keep (ADR 0006).
--
-- mySFA stores no passwords: the identity provider authenticates, and users.subject links a
-- profile to the provider's account on first sign-in.
--
-- Unlike reference data these tables use hard deletes: groups and navigation are configuration
-- (retire them with active = false), and only never-used user registrations can be deleted.
-- Deleting a group cascades to memberships and navigation visibility.

drop table system_menus;
drop table system_modules;
drop table users;
drop table usergroups;
drop sequence system_menus_seq;
drop sequence system_modules_seq;
drop sequence users_seq;
drop sequence usergroups_seq;

-- Groups grant permissions and navigation to their members; optionally limited to one country.
create table user_groups (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    description varchar(500),
    country_id  uuid         references countries (id),
    active      boolean      not null
);
create unique index user_groups_code_key on user_groups (code);

-- Permission names come from the application's catalog (shared.security.Permission).
create table user_group_permissions (
    group_id   uuid        not null references user_groups (id) on delete cascade,
    permission varchar(60) not null,
    primary key (group_id, permission)
);

-- The staff directory.
create table users (
    id              uuid          primary key,
    version         bigint        not null,
    created_at      timestamptz   not null,
    created_by      varchar(255)  not null,
    updated_at      timestamptz   not null,
    updated_by      varchar(255)  not null,
    subject         varchar(255),                      -- identity provider "sub"; null until first sign-in
    email           varchar(254)  not null check (email = lower(email) and email like '%@%'),
    first_name      varchar(100)  not null check (first_name <> ''),
    middle_name     varchar(100),
    last_name       varchar(100),
    phone           varchar(32),
    employee_number varchar(40),
    job_title       varchar(100),
    gender          varchar(20)   check (gender in ('FEMALE', 'MALE', 'OTHER', 'UNDISCLOSED')),
    photo_url       varchar(2048),
    department_id   uuid          references departments (id),
    country_id      uuid          references countries (id),
    region_id       uuid          references regions (id),
    manager_id      uuid          references users (id) on delete set null check (manager_id <> id),
    activity_alerts boolean       not null,
    active          boolean       not null,
    last_seen_at    timestamptz,
    check (region_id is null or country_id is not null)
);
create unique index users_subject_key on users (subject) where subject is not null;
create unique index users_email_key on users (email);
create unique index users_employee_number_key on users (employee_number) where employee_number is not null;
create index users_manager_id on users (manager_id);

create table user_group_memberships (
    user_id  uuid not null references users (id) on delete cascade,
    group_id uuid not null references user_groups (id) on delete cascade,
    primary key (user_id, group_id)
);
create index user_group_memberships_group_id on user_group_memberships (group_id);

-- Server-driven navigation: top-level modules and the menus inside them. An empty group list
-- means "visible to everyone"; a null country means "every country".
create table navigation_modules (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    icon        varchar(40),
    path        varchar(200) not null check (path like '/%'),
    position    integer      not null check (position >= 1),
    country_id  uuid         references countries (id),
    active      boolean      not null
);
create unique index navigation_modules_code_key on navigation_modules (code);

create table navigation_module_groups (
    module_id uuid not null references navigation_modules (id) on delete cascade,
    group_id  uuid not null references user_groups (id) on delete cascade,
    primary key (module_id, group_id)
);

create table navigation_menus (
    id          uuid         primary key,
    version     bigint       not null,
    created_at  timestamptz  not null,
    created_by  varchar(255) not null,
    updated_at  timestamptz  not null,
    updated_by  varchar(255) not null,
    module_id   uuid         not null references navigation_modules (id),
    code        varchar(40)  not null check (code ~ '^[A-Z][A-Z0-9_]*$'),
    name        varchar(100) not null check (name <> ''),
    path        varchar(200) not null check (path like '/%'),
    position    integer      not null check (position >= 1),
    active      boolean      not null
);
create unique index navigation_menus_module_code_key on navigation_menus (module_id, code);
create index navigation_menus_module_id on navigation_menus (module_id);

create table navigation_menu_groups (
    menu_id  uuid not null references navigation_menus (id) on delete cascade,
    group_id uuid not null references user_groups (id) on delete cascade,
    primary key (menu_id, group_id)
);
