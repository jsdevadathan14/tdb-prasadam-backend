-- The daily collection report reads one temple's orders placed within one day.
CREATE INDEX idx_prasadam_orders_temple_placed_at ON prasadam_orders (temple_id, placed_at);
