-- Whole-bill discount of a restaurant bill: the rule, the reason and who gave it (all nullable: no discount).
alter table table_bills
    add column if not exists discount_type varchar(20),
    add column if not exists discount_value numeric(10,2),
    add column if not exists discount_reason varchar(255),
    add column if not exists discounted_by_user_id uuid,
    add column if not exists discounted_at timestamp(6) with time zone;

alter table table_bills
    add constraint ck_table_bills_discount_type check (discount_type is null or discount_type in ('PERCENT','AMOUNT'));
