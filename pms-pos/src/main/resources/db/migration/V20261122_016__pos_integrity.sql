DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY[
      'pos_terminal', 'pos_product_category', 'pos_product', 'pos_register_session',
      'pos_sale', 'pos_sale_item', 'pos_sale_number_counter'] LOOP
    EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (hotel_id) REFERENCES hotels (id)',
                   t, 'fk_' || t || '_hotel');
  END LOOP;
END $$;

CREATE INDEX IF NOT EXISTS idx_pos_sale_hotel_branch           ON pos_sale (hotel_id, hotel_branch_id);
CREATE INDEX IF NOT EXISTS idx_pos_sale_item_hotel_sale        ON pos_sale_item (hotel_id, sale_id);
CREATE INDEX IF NOT EXISTS idx_pos_product_hotel_branch_status ON pos_product (hotel_id, hotel_branch_id, status);
