-- When the order was cancelled; NULL while it is placed. Lets finance trace why an earlier day's report changed.
ALTER TABLE prasadam_orders ADD COLUMN cancelled_at TIMESTAMP(6) WITH TIME ZONE;
