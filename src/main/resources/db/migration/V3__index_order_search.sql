-- One index per common order search. Each starts with the columns compared for equality and ends with
-- id, the sort column, so a search reads only its own orders and not the whole table.
CREATE INDEX idx_prasadam_orders_temple_phone ON prasadam_orders (temple_id, phone, id);
CREATE INDEX idx_prasadam_orders_temple_date_status ON prasadam_orders (temple_id, collection_date, status, id);
CREATE INDEX idx_prasadam_orders_temple_status ON prasadam_orders (temple_id, status, id);
CREATE INDEX idx_prasadam_orders_temple ON prasadam_orders (temple_id, id);
