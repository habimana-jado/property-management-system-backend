-- Rules the entities cannot express. Many repeat what VendorBillService already enforces: the database is the last line.

DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY[
      'expense_vendor', 'expense_category', 'expense_vendor_bill',
      'expense_vendor_bill_line', 'expense_vendor_payment'] LOOP
    EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (hotel_id) REFERENCES hotels (id)',
                   t, 'fk_' || t || '_hotel');
  END LOOP;
END $$;

-- Names are unique per hotel regardless of capitalization.
CREATE UNIQUE INDEX uk_expense_vendor_hotel_lname   ON expense_vendor (hotel_id, lower(name));
CREATE UNIQUE INDEX uk_expense_category_hotel_lname ON expense_category (hotel_id, lower(name));

ALTER TABLE expense_vendor
    ADD CONSTRAINT ck_expense_vendor_status CHECK (status IN ('ACTIVE', 'INACTIVE'));
ALTER TABLE expense_category
    ADD CONSTRAINT ck_expense_category_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    ADD CONSTRAINT ck_expense_category_kind   CHECK (kind IN ('COST_OF_GOODS', 'OPERATING'));

-- A bill: positive total, total = subtotal + tax, never overpaid, and the status always agrees with the amounts.
ALTER TABLE expense_vendor_bill
    ADD CONSTRAINT ck_vendor_bill_amounts
        CHECK (subtotal >= 0 AND tax_amount >= 0 AND total_amount > 0
               AND total_amount = subtotal + tax_amount
               AND amount_paid >= 0 AND amount_paid <= total_amount),
    ADD CONSTRAINT ck_vendor_bill_status_matches_amounts
        CHECK ((status = 'UNPAID'         AND amount_paid = 0)
            OR (status = 'PARTIALLY_PAID' AND amount_paid > 0 AND amount_paid < total_amount)
            OR (status = 'PAID'           AND amount_paid = total_amount)
            OR (status = 'CANCELLED'      AND amount_paid = 0)),
    ADD CONSTRAINT ck_vendor_bill_due_date CHECK (due_date IS NULL OR due_date >= bill_date);

-- The same vendor invoice cannot be recorded twice, unless the first was cancelled (cancel and enter again).
CREATE UNIQUE INDEX uk_vendor_bill_invoice ON expense_vendor_bill (hotel_id, vendor_id, vendor_invoice_no)
    WHERE vendor_invoice_no IS NOT NULL AND status <> 'CANCELLED';

ALTER TABLE expense_vendor_bill_line
    ADD CONSTRAINT ck_vendor_bill_line_amounts CHECK (quantity > 0 AND unit_price >= 0 AND line_total >= 0);

ALTER TABLE expense_vendor_payment
    ADD CONSTRAINT ck_vendor_payment_amount CHECK (amount > 0),
    ADD CONSTRAINT ck_vendor_payment_status CHECK (status IN ('COMPLETED', 'VOIDED'));
-- No check on the payment method: it is the shared EPaymentMethod enum, and a copy of its values here would go stale.
