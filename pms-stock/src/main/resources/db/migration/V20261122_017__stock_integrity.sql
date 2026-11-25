-- stock_unit_of_measure is deliberately global (shared reference data), so it has no hotel_id.
DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY[
      'stock_branch_settings', 'stock_document_sequence', 'stock_store', 'stock_store_assignment',
      'stock_balance', 'stock_document', 'stock_document_line', 'stock_movement', 'stock_stocktake',
      'stock_stocktake_line', 'stock_category', 'stock_item', 'stock_item_packaging', 'stock_recipe',
      'stock_recipe_line'] LOOP
    EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (hotel_id) REFERENCES hotels (id)',
                   t, 'fk_' || t || '_hotel');
  END LOOP;
END $$;
