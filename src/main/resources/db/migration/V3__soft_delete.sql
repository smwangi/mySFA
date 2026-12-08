-- Soft deletes.
--
-- Rows are never physically deleted any more: Hibernate's @SoftDelete(strategy = TIMESTAMP) sets
-- deleted_at instead and hides those rows from every query and lookup. deleted_at is NULL for
-- live rows and records when a row was deleted.
--
-- The legacy ISDELETED flag (0/1, nullable, writable by API clients) is replaced: rows flagged as
-- deleted keep that state, stamped with the migration time because the original deletion time
-- was never recorded. audit_trail and email_logs are append-only logs and colors is a fixed
-- lookup, so none of them get the column.

-- Tables that had ISDELETED: carry the flag over, then drop it.
alter table account_ratings add column deleted_at timestamp(6) with time zone;
update account_ratings set deleted_at = current_timestamp where isdeleted <> 0;
alter table account_ratings drop column isdeleted;

alter table account_types add column deleted_at timestamp(6) with time zone;
update account_types set deleted_at = current_timestamp where isdeleted <> 0;
alter table account_types drop column isdeleted;

alter table account_visits add column deleted_at timestamp(6) with time zone;
update account_visits set deleted_at = current_timestamp where isdeleted <> 0;
alter table account_visits drop column isdeleted;

alter table accounts add column deleted_at timestamp(6) with time zone;
update accounts set deleted_at = current_timestamp where isdeleted <> 0;
alter table accounts drop column isdeleted;

alter table categories add column deleted_at timestamp(6) with time zone;
update categories set deleted_at = current_timestamp where isdeleted <> 0;
alter table categories drop column isdeleted;

alter table contact_types add column deleted_at timestamp(6) with time zone;
update contact_types set deleted_at = current_timestamp where isdeleted <> 0;
alter table contact_types drop column isdeleted;

alter table contacts add column deleted_at timestamp(6) with time zone;
update contacts set deleted_at = current_timestamp where isdeleted <> 0;
alter table contacts drop column isdeleted;

alter table countries add column deleted_at timestamp(6) with time zone;
update countries set deleted_at = current_timestamp where isdeleted <> 0;
alter table countries drop column isdeleted;

alter table departments add column deleted_at timestamp(6) with time zone;
update departments set deleted_at = current_timestamp where isdeleted <> 0;
alter table departments drop column isdeleted;

alter table industries add column deleted_at timestamp(6) with time zone;
update industries set deleted_at = current_timestamp where isdeleted <> 0;
alter table industries drop column isdeleted;

alter table opportunities add column deleted_at timestamp(6) with time zone;
update opportunities set deleted_at = current_timestamp where isdeleted <> 0;
alter table opportunities drop column isdeleted;

alter table opportunity_sources add column deleted_at timestamp(6) with time zone;
update opportunity_sources set deleted_at = current_timestamp where isdeleted <> 0;
alter table opportunity_sources drop column isdeleted;

alter table opportunity_types add column deleted_at timestamp(6) with time zone;
update opportunity_types set deleted_at = current_timestamp where isdeleted <> 0;
alter table opportunity_types drop column isdeleted;

alter table products add column deleted_at timestamp(6) with time zone;
update products set deleted_at = current_timestamp where isdeleted <> 0;
alter table products drop column isdeleted;

alter table sales add column deleted_at timestamp(6) with time zone;
update sales set deleted_at = current_timestamp where isdeleted <> 0;
alter table sales drop column isdeleted;

alter table salestages add column deleted_at timestamp(6) with time zone;
update salestages set deleted_at = current_timestamp where isdeleted <> 0;
alter table salestages drop column isdeleted;

alter table system_menus add column deleted_at timestamp(6) with time zone;
update system_menus set deleted_at = current_timestamp where isdeleted <> 0;
alter table system_menus drop column isdeleted;

alter table system_modules add column deleted_at timestamp(6) with time zone;
update system_modules set deleted_at = current_timestamp where isdeleted <> 0;
alter table system_modules drop column isdeleted;

alter table targets add column deleted_at timestamp(6) with time zone;
update targets set deleted_at = current_timestamp where isdeleted <> 0;
alter table targets drop column isdeleted;

alter table usergroups add column deleted_at timestamp(6) with time zone;
update usergroups set deleted_at = current_timestamp where isdeleted <> 0;
alter table usergroups drop column isdeleted;

alter table users add column deleted_at timestamp(6) with time zone;
update users set deleted_at = current_timestamp where isdeleted <> 0;
alter table users drop column isdeleted;

-- Tables exposed through the API that had no deletion flag.
alter table activity_types add column deleted_at timestamp(6) with time zone;
alter table regions add column deleted_at timestamp(6) with time zone;
alter table visitmodes add column deleted_at timestamp(6) with time zone;
