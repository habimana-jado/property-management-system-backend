-- Units of measure: system units stay shared (hotel_id null); a hotel may add custom units of its own.
ALTER TABLE stock_unit_of_measure ADD COLUMN IF NOT EXISTS hotel_id uuid REFERENCES hotels (id);
ALTER TABLE stock_unit_of_measure ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true;

-- the baseline made the code globally unique: drop that one-column unique constraint whatever it is called
DO $$
DECLARE c text;
BEGIN
    SELECT conname INTO c FROM pg_constraint
    WHERE conrelid = 'stock_unit_of_measure'::regclass AND contype = 'u' AND array_length(conkey, 1) = 1
      AND conkey[1] = (SELECT attnum FROM pg_attribute WHERE attrelid = 'stock_unit_of_measure'::regclass AND attname = 'code');
    IF c IS NOT NULL THEN
        EXECUTE format('ALTER TABLE stock_unit_of_measure DROP CONSTRAINT %I', c);
    END IF;
END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_unit_system_code ON stock_unit_of_measure (code) WHERE hotel_id IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_unit_hotel_code ON stock_unit_of_measure (hotel_id, code) WHERE hotel_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_stock_unit_hotel ON stock_unit_of_measure (hotel_id);
