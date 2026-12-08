-- Default user groups and navigation (ADR 0010). Admins can change all of it.
--
-- Ids are fixed literals, the same in every environment. No users are seeded: people get a
-- profile when they first sign in, and an administrator then adds them to groups.
-- Navigation paths are client routes; areas whose API arrives in a later phase are listed
-- already so the clients can be built against the final structure.

insert into user_groups (id, version, created_at, created_by, updated_at, updated_by, code, name, description, active) values
    ('01a252f3-37e8-72db-b497-f08917a11b08', 0, now(), 'system', now(), 'system', 'ADMINISTRATORS', 'Administrators', 'Configure mySFA: users, groups, navigation and reference data.', true),
    ('01a252f3-37e9-7860-a3c9-9cd4e923bc55', 0, now(), 'system', now(), 'system', 'SALES_MANAGERS', 'Sales managers', 'Lead sales teams.', true),
    ('01a252f3-37ea-7d08-a435-75bdd6cdeaa4', 0, now(), 'system', now(), 'system', 'SALES_REPS', 'Sales representatives', 'Field and inside sales.', true);

insert into user_group_permissions (group_id, permission) values
    ('01a252f3-37e8-72db-b497-f08917a11b08', 'REFERENCE_DATA_MANAGE'),
    ('01a252f3-37e8-72db-b497-f08917a11b08', 'USERS_MANAGE'),
    ('01a252f3-37e8-72db-b497-f08917a11b08', 'NAVIGATION_MANAGE');

insert into navigation_modules (id, version, created_at, created_by, updated_at, updated_by, code, name, icon, path, position, active) values
    ('01a252f3-37eb-75d9-87c0-0de51cd71769', 0, now(), 'system', now(), 'system', 'DASHBOARD', 'Dashboard', 'gauge', '/dashboard', 1, true),
    ('01a252f3-37ed-7afd-b1a9-7cf9b277e05e', 0, now(), 'system', now(), 'system', 'CUSTOMERS', 'Customers', 'building', '/customers', 2, true),
    ('01a252f3-37f0-70ad-9af8-536e17e6882c', 0, now(), 'system', now(), 'system', 'PIPELINE', 'Pipeline', 'funnel', '/pipeline', 3, true),
    ('01a252f3-37f4-769c-8c3b-7fd1e5e05c98', 0, now(), 'system', now(), 'system', 'FIELDWORK', 'Field work', 'map-pin', '/fieldwork', 4, true),
    ('01a252f3-37f7-76f9-8ae0-656f9ff6814b', 0, now(), 'system', now(), 'system', 'CATALOG', 'Catalog', 'package', '/catalog', 5, true),
    ('01a252f3-37f9-7b5d-a9fd-81dac39edcfc', 0, now(), 'system', now(), 'system', 'ASSISTANT', 'Assistant', 'sparkles', '/assistant', 6, true),
    ('01a252f3-37fa-745d-819e-d207efc2247a', 0, now(), 'system', now(), 'system', 'ADMINISTRATION', 'Administration', 'settings', '/admin', 7, true);

-- Administration is shown only to administrators (and to the ADMIN role, which sees everything).
insert into navigation_module_groups (module_id, group_id) values
    ('01a252f3-37fa-745d-819e-d207efc2247a', '01a252f3-37e8-72db-b497-f08917a11b08');

insert into navigation_menus (id, version, created_at, created_by, updated_at, updated_by, module_id, code, name, path, position, active) values
    ('01a252f3-37ec-7b32-9037-5db7810a1560', 0, now(), 'system', now(), 'system', '01a252f3-37eb-75d9-87c0-0de51cd71769', 'OVERVIEW', 'Overview', '/dashboard', 1, true),
    ('01a252f3-37ee-7d71-aced-6b044cfe5529', 0, now(), 'system', now(), 'system', '01a252f3-37ed-7afd-b1a9-7cf9b277e05e', 'ACCOUNTS', 'Accounts', '/customers/accounts', 1, true),
    ('01a252f3-37ef-7792-86d0-5e92cff5979c', 0, now(), 'system', now(), 'system', '01a252f3-37ed-7afd-b1a9-7cf9b277e05e', 'CONTACTS', 'Contacts', '/customers/contacts', 2, true),
    ('01a252f3-37f1-735c-9098-63bba42de41d', 0, now(), 'system', now(), 'system', '01a252f3-37f0-70ad-9af8-536e17e6882c', 'OPPORTUNITIES', 'Opportunities', '/pipeline/opportunities', 1, true),
    ('01a252f3-37f2-76d2-a426-45a275bce1d4', 0, now(), 'system', now(), 'system', '01a252f3-37f0-70ad-9af8-536e17e6882c', 'SALES', 'Sales', '/pipeline/sales', 2, true),
    ('01a252f3-37f3-7de2-8369-64b1111b5d5f', 0, now(), 'system', now(), 'system', '01a252f3-37f0-70ad-9af8-536e17e6882c', 'TARGETS', 'Targets', '/pipeline/targets', 3, true),
    ('01a252f3-37f5-7167-aa33-358d39b982c0', 0, now(), 'system', now(), 'system', '01a252f3-37f4-769c-8c3b-7fd1e5e05c98', 'VISITS', 'Visits', '/fieldwork/visits', 1, true),
    ('01a252f3-37f6-7d47-8cce-e8f8fd1f28ef', 0, now(), 'system', now(), 'system', '01a252f3-37f4-769c-8c3b-7fd1e5e05c98', 'CALENDAR', 'Calendar', '/fieldwork/calendar', 2, true),
    ('01a252f3-37f8-7397-a59a-1e9160e1b9fe', 0, now(), 'system', now(), 'system', '01a252f3-37f7-76f9-8ae0-656f9ff6814b', 'PRODUCTS', 'Products', '/catalog/products', 1, true),
    ('01a252f3-37fb-7012-97d8-3e10bf87a6c0', 0, now(), 'system', now(), 'system', '01a252f3-37fa-745d-819e-d207efc2247a', 'USERS', 'Users', '/admin/users', 1, true),
    ('01a252f3-37fc-7f4a-8d5d-8c79b94e1251', 0, now(), 'system', now(), 'system', '01a252f3-37fa-745d-819e-d207efc2247a', 'USER_GROUPS', 'User groups', '/admin/user-groups', 2, true),
    ('01a252f3-37fd-7009-b2d4-13036d286571', 0, now(), 'system', now(), 'system', '01a252f3-37fa-745d-819e-d207efc2247a', 'NAVIGATION', 'Navigation', '/admin/navigation', 3, true),
    ('01a252f3-37fe-7a79-be06-79ae02d376d9', 0, now(), 'system', now(), 'system', '01a252f3-37fa-745d-819e-d207efc2247a', 'REFERENCE_DATA', 'Reference data', '/admin/reference-data', 4, true);
