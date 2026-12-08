-- A replayed POST must return the same ETag as the original response, so that a client that
-- retried a create can go straight on to a conditional update (If-Match).
alter table idempotency_keys add column response_etag varchar(255);
