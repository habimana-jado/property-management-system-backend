ALTER TABLE payments ADD CONSTRAINT fk_payments_hotel FOREIGN KEY (hotel_id) REFERENCES hotels (id);

-- Hibernate adds hotel_id = ? to every payments query, so it leads the index.
CREATE INDEX idx_payments_hotel_payable ON payments (hotel_id, payable_id, payable_type);

-- PaymentService rejects non-positive amounts; the database refuses them too.
ALTER TABLE payments ADD CONSTRAINT ck_payments_amount_positive CHECK (amount > 0);
