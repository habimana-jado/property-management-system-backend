-- When a business's day starts (daily figures such as cashier takings follow it). Midnight until a hotel changes it.
ALTER TABLE hotels ADD COLUMN IF NOT EXISTS business_day_start time without time zone NOT NULL DEFAULT '00:00';
