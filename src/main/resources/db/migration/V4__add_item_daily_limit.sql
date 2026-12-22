-- NULL means the item has no daily limit.
ALTER TABLE prasadam_items ADD COLUMN daily_limit INT;
ALTER TABLE prasadam_items ADD CONSTRAINT ck_prasadam_items_daily_limit CHECK (daily_limit > 0);
