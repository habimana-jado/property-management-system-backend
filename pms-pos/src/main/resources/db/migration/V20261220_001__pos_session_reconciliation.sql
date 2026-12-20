-- Shift reconciliation of card and mobile money, and the credit sold during the shift (all nullable: older shifts have none).
alter table pos_register_session
    add column if not exists expected_card numeric(10,2),
    add column if not exists declared_card numeric(10,2),
    add column if not exists card_variance numeric(10,2),
    add column if not exists expected_mobile_money numeric(10,2),
    add column if not exists declared_mobile_money numeric(10,2),
    add column if not exists mobile_money_variance numeric(10,2),
    add column if not exists credit_sales_total numeric(10,2);
