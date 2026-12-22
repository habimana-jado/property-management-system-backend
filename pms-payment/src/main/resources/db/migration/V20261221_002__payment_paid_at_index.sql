-- Daily takings read payments of one type inside a time window; Hibernate leads every query with hotel_id.
CREATE INDEX IF NOT EXISTS idx_payments_hotel_type_paid_at ON payments (hotel_id, payable_type, paid_at);
