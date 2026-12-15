-- Tables of the expense module (vendors, categories, vendor bills and their payments).
-- Written by hand because the module is newer than the generated baseline; the migration test checks it against the entities.

CREATE TABLE expense_vendor (
    id                  uuid                        NOT NULL,
    hotel_id            uuid                        NOT NULL,
    created_at          timestamp(6) with time zone,
    updated_at          timestamp(6) with time zone,
    created_by_user_id  uuid,
    updated_by_user_id  uuid,
    name                varchar(150)                NOT NULL,
    phone               varchar(30),
    email               varchar(150),
    tin_number          varchar(50),
    address             varchar(255),
    notes               varchar(500),
    status              varchar(20)                 NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_expense_vendor_hotel_name UNIQUE (hotel_id, name)
);

CREATE TABLE expense_category (
    id                  uuid                        NOT NULL,
    hotel_id            uuid                        NOT NULL,
    created_at          timestamp(6) with time zone,
    updated_at          timestamp(6) with time zone,
    created_by_user_id  uuid,
    updated_by_user_id  uuid,
    name                varchar(100)                NOT NULL,
    kind                varchar(20)                 NOT NULL,
    status              varchar(20)                 NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_expense_category_hotel_name UNIQUE (hotel_id, name)
);

CREATE TABLE expense_vendor_bill (
    id                  uuid                        NOT NULL,
    hotel_id            uuid                        NOT NULL,
    created_at          timestamp(6) with time zone,
    updated_at          timestamp(6) with time zone,
    created_by_user_id  uuid,
    updated_by_user_id  uuid,
    vendor_id           uuid                        NOT NULL,
    branch_id           uuid,
    vendor_invoice_no   varchar(60),
    bill_date           date                        NOT NULL,
    due_date            date,
    status              varchar(20)                 NOT NULL,
    subtotal            numeric(19,2)               NOT NULL,
    tax_amount          numeric(19,2)               NOT NULL,
    total_amount        numeric(19,2)               NOT NULL,
    amount_paid         numeric(19,2)               NOT NULL,
    notes               varchar(500),
    stock_document_id   uuid,
    cancel_reason       varchar(255),
    cancelled_at        timestamp(6) with time zone,
    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_bill_vendor FOREIGN KEY (vendor_id) REFERENCES expense_vendor (id)
);
CREATE INDEX idx_vendor_bill_vendor     ON expense_vendor_bill (vendor_id);
CREATE INDEX idx_vendor_bill_status_due ON expense_vendor_bill (status, due_date);

CREATE TABLE expense_vendor_bill_line (
    id                  uuid                        NOT NULL,
    hotel_id            uuid                        NOT NULL,
    created_at          timestamp(6) with time zone,
    updated_at          timestamp(6) with time zone,
    created_by_user_id  uuid,
    updated_by_user_id  uuid,
    bill_id             uuid                        NOT NULL,
    category_id         uuid                        NOT NULL,
    line_no             integer                     NOT NULL,
    description         varchar(255)                NOT NULL,
    quantity            numeric(19,3)               NOT NULL,
    unit_price          numeric(19,2)               NOT NULL,
    line_total          numeric(19,2)               NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_bill_line_bill     FOREIGN KEY (bill_id)     REFERENCES expense_vendor_bill (id),
    CONSTRAINT fk_vendor_bill_line_category FOREIGN KEY (category_id) REFERENCES expense_category (id)
);
CREATE INDEX idx_vendor_bill_line_bill ON expense_vendor_bill_line (bill_id);

CREATE TABLE expense_vendor_payment (
    id                  uuid                        NOT NULL,
    hotel_id            uuid                        NOT NULL,
    created_at          timestamp(6) with time zone,
    updated_at          timestamp(6) with time zone,
    created_by_user_id  uuid,
    updated_by_user_id  uuid,
    bill_id             uuid                        NOT NULL,
    amount              numeric(19,2)               NOT NULL,
    method              varchar(20)                 NOT NULL,
    paid_on             date                        NOT NULL,
    reference           varchar(100),
    status              varchar(20)                 NOT NULL,
    void_reason         varchar(255),
    voided_at           timestamp(6) with time zone,
    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_payment_bill FOREIGN KEY (bill_id) REFERENCES expense_vendor_bill (id)
);
CREATE INDEX idx_vendor_payment_bill ON expense_vendor_payment (bill_id);
