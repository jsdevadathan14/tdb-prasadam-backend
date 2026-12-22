-- One index per common order search. Each holds the columns compared for equality and then id, the sort
-- column, so the database reads only matching orders, already sorted, and stops once a page is full.
-- Listing a temple's orders with no filter uses the index H2 creates for the temple_id foreign key.
CREATE INDEX idx_prasadam_orders_temple_phone ON prasadam_orders (temple_id, phone, id);
CREATE INDEX idx_prasadam_orders_temple_date ON prasadam_orders (temple_id, collection_date, id);
CREATE INDEX idx_prasadam_orders_temple_date_status ON prasadam_orders (temple_id, collection_date, status, id);
CREATE INDEX idx_prasadam_orders_temple_status ON prasadam_orders (temple_id, status, id);
