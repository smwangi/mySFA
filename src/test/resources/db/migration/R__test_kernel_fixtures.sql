-- Test-only table for the shared-kernel tests (AggregateRootTest). Lives under src/test, so it
-- is applied only to test databases, as a repeatable migration that runs after the real ones.
create table if not exists kernel_test_widgets (
    id             uuid          primary key,
    version        bigint        not null,
    created_at     timestamptz   not null,
    created_by     varchar(255)  not null,
    updated_at     timestamptz   not null,
    updated_by     varchar(255)  not null,
    name           varchar(100)  not null,
    price_amount   numeric(19,4),
    price_currency varchar(3)
);
