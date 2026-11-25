ALTER TABLE credit_customers ADD CONSTRAINT fk_credit_customers_hotel FOREIGN KEY (hotel_id) REFERENCES hotels (id);
ALTER TABLE receivables      ADD CONSTRAINT fk_receivables_hotel      FOREIGN KEY (hotel_id) REFERENCES hotels (id);

ALTER TABLE credit_customers ADD CONSTRAINT ck_credit_customers_limit CHECK (credit_limit >= 0);

-- A receivable can never be overpaid, or owe a negative amount.
ALTER TABLE receivables ADD CONSTRAINT ck_receivables_amounts
    CHECK (original_amount > 0 AND amount_paid >= 0 AND amount_paid <= original_amount);
