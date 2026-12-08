-- Database-generated primary keys.
--
-- Until now every id was assigned by the client (the original Oracle schema presumably used
-- triggers). Each Long-keyed entity now uses @GeneratedValue(strategy = SEQUENCE), which expects
-- a sequence named <table>_seq. "increment by 50" matches Hibernate's default allocation size:
-- Hibernate reserves ids in blocks of 50 to avoid a database round trip per insert.
--
-- Sequences start at 1. A database that already holds rows with manually assigned ids must move
-- each sequence past its table's max id before inserting (e.g. with setval on PostgreSQL).

create sequence account_ratings_seq start with 1 increment by 50;
create sequence account_types_seq start with 1 increment by 50;
create sequence account_visits_seq start with 1 increment by 50;
create sequence accounts_seq start with 1 increment by 50;
create sequence activity_types_seq start with 1 increment by 50;
create sequence audit_trail_seq start with 1 increment by 50;
create sequence categories_seq start with 1 increment by 50;
create sequence contact_types_seq start with 1 increment by 50;
create sequence contacts_seq start with 1 increment by 50;
create sequence countries_seq start with 1 increment by 50;
create sequence departments_seq start with 1 increment by 50;
create sequence email_logs_seq start with 1 increment by 50;
create sequence industries_seq start with 1 increment by 50;
create sequence opportunities_seq start with 1 increment by 50;
create sequence opportunity_sources_seq start with 1 increment by 50;
create sequence opportunity_types_seq start with 1 increment by 50;
create sequence products_seq start with 1 increment by 50;
create sequence regions_seq start with 1 increment by 50;
create sequence sales_seq start with 1 increment by 50;
create sequence salestages_seq start with 1 increment by 50;
create sequence system_menus_seq start with 1 increment by 50;
create sequence system_modules_seq start with 1 increment by 50;
create sequence targets_seq start with 1 increment by 50;
create sequence usergroups_seq start with 1 increment by 50;
create sequence users_seq start with 1 increment by 50;
create sequence visitmodes_seq start with 1 increment by 50;
