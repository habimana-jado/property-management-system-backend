-- Baseline for the credit module, generated from the JPA entities. Do not edit after it has been applied.

create table credit_customers (active boolean not null, credit_allowed boolean not null, credit_limit numeric(19,2) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, phone_number varchar(20) not null, full_name varchar(255) not null, primary key (id), constraint uk_credit_customer_hotel_phone unique (hotel_id, phone_number));

create table receivables (amount_paid numeric(19,2) not null, due_date date not null, original_amount numeric(19,2) not null, written_off_amount numeric(19,2), created_at timestamp(6) with time zone, issued_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone, written_off_at timestamp(6) with time zone, created_by_user_id uuid, customer_id uuid not null, hotel_id uuid not null, id uuid not null, origin_branch_id uuid, source_id uuid not null, updated_by_user_id uuid, source_reference varchar(255) not null, source_type varchar(255) not null check ((source_type in ('ROOM_BOOKING','TABLE_BILL','POS_SALE','RECEIVABLE'))), status varchar(255) not null check ((status in ('OUTSTANDING','PARTIALLY_SETTLED','SETTLED','WRITTEN_OFF'))), write_off_reason varchar(255), written_off_by varchar(255), primary key (id), constraint uk_receivable_source unique (source_type, source_id));

create index idx_receivable_hotel_customer_status on receivables (hotel_id, customer_id, status);

alter table if exists receivables add constraint FKeihcpim9gwi486mis5o829dgd foreign key (customer_id) references credit_customers;
