DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY[
      'restaurants', 'table_masters', 'table_bills', 'table_bill_items',
      'menu_categories', 'menu_masters', 'bill_number_counters'] LOOP
    EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (hotel_id) REFERENCES hotels (id)',
                   t, 'fk_' || t || '_hotel');
  END LOOP;
END $$;

-- The hot paths: a table's active bill, and a bill's items.
CREATE INDEX idx_table_bills_hotel_table_status ON table_bills (hotel_id, table_master_id, bill_status);
CREATE INDEX idx_table_bill_items_hotel_bill    ON table_bill_items (hotel_id, table_bill_id, status);

-- A table has at most one bill that is still being worked on. Closes the race where two waiters open a bill together.
-- (PARTIALLY_PAID is left out on purpose: a table may start a new bill while an older one is only part paid.)
CREATE UNIQUE INDEX uk_one_open_bill_per_table ON table_bills (table_master_id)
    WHERE bill_status IN ('OPEN', 'BILL_REQUESTED');
