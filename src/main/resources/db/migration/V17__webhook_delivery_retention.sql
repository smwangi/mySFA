alter table webhook_deliveries add column finished_at timestamptz;

update webhook_deliveries d
set finished_at = coalesce(d.delivered_at, (
    select max(a.attempted_at + a.duration_ms * interval '1 millisecond')
    from webhook_delivery_attempts a where a.delivery_id = d.id
), now())
where d.status <> 'PENDING';

alter table webhook_deliveries add constraint webhook_delivery_finished
    check ((status = 'PENDING') = (finished_at is null));
create index webhook_deliveries_finished on webhook_deliveries (finished_at) where finished_at is not null;
