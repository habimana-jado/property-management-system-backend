-- Baseline for the pos module, generated from the JPA entities. Do not edit after it has been applied.

create table pos_product (track_inventory boolean not null, unit_price numeric(10,2) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, category_id uuid not null, created_by_user_id uuid, hotel_branch_id uuid not null, hotel_id uuid not null, id uuid not null, stock_item_id uuid, updated_by_user_id uuid, status varchar(20) not null check ((status in ('ACTIVE','INACTIVE'))), barcode varchar(50), sku varchar(50) not null, name varchar(150) not null, image_url varchar(500), primary key (id), unique (hotel_branch_id, sku), unique (hotel_branch_id, barcode));

create table pos_product_category (created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_branch_id uuid not null, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, status varchar(20) not null check ((status in ('ACTIVE','INACTIVE'))), category_name varchar(100) not null, primary key (id), unique (hotel_branch_id, category_name));

create table pos_register_session (actual_closing_cash numeric(10,2), expected_closing_cash numeric(10,2), opening_cash numeric(10,2) not null, variance numeric(10,2), closed_at timestamp(6), created_at timestamp(6) with time zone, opened_at timestamp(6) not null, updated_at timestamp(6) with time zone, cashier_id uuid not null, created_by_user_id uuid, hotel_branch_id uuid not null, hotel_id uuid not null, id uuid not null, terminal_id uuid not null, updated_by_user_id uuid, status varchar(20) not null check ((status in ('OPEN','CLOSED'))), primary key (id));

create table pos_sale (discount_total numeric(10,2) not null, grand_total numeric(10,2) not null, subtotal numeric(10,2) not null, tax_total numeric(10,2) not null, completed_at timestamp(6), created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, cashier_id uuid not null, created_by_user_id uuid, customer_id uuid, hotel_branch_id uuid not null, hotel_id uuid not null, id uuid not null, register_session_id uuid not null, updated_by_user_id uuid, status varchar(20) not null check ((status in ('DRAFT','HELD','COMPLETED','CANCELLED','PARTIALLY_REFUNDED','REFUNDED','ON_CREDIT'))), sale_number varchar(30) not null, primary key (id), unique (hotel_branch_id, sale_number));

create table pos_sale_item (discount_amount numeric(10,2) not null, line_total numeric(10,2) not null, quantity integer not null, unit_price_at_sale_time numeric(10,2) not null, hotel_id uuid not null, id uuid not null, product_id uuid not null, sale_id uuid not null, primary key (id));

create table pos_sale_number_counter (last_number bigint not null, hotel_branch_id uuid not null, hotel_id uuid not null, primary key (hotel_branch_id));

create table pos_terminal (hotel_branch_id uuid not null, hotel_id uuid not null, id uuid not null, status varchar(20) not null check ((status in ('ACTIVE','INACTIVE'))), code varchar(30) not null, name varchar(100) not null, primary key (id), unique (hotel_branch_id, code));

alter table if exists pos_product add constraint FKg8pmfkmilvubngy1n6ufyobii foreign key (category_id) references pos_product_category;

alter table if exists pos_register_session add constraint FK5aijai2a1t1s790mo910cdhii foreign key (terminal_id) references pos_terminal;

alter table if exists pos_sale add constraint FKec9q5vbs29i0wf20oawb59mjc foreign key (register_session_id) references pos_register_session;

alter table if exists pos_sale_item add constraint FKgmelm6ntsjfypqgp97tffcc63 foreign key (product_id) references pos_product;

alter table if exists pos_sale_item add constraint FK4fjl33vae03diah35md4orn6m foreign key (sale_id) references pos_sale;
