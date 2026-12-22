-- Daily takings read the credit granted for one source type inside a time window.
CREATE INDEX IF NOT EXISTS idx_receivable_hotel_type_issued ON receivables (hotel_id, source_type, issued_at);
