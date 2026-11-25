-- Baseline for the restaurant module, generated from the JPA entities. Do not edit after it has been applied.

create table bill_number_counters (last_number bigint not null, hotel_id uuid not null, restaurant_id uuid not null, primary key (restaurant_id));

create table menu_categories (display_order integer, hotel_id uuid not null, id uuid not null, restaurant_id uuid, name varchar(255) not null, primary key (id), constraint uk_menu_category_restaurant_name unique (restaurant_id, name));

create table menu_masters (track_inventory boolean not null, unit_price numeric(10,2) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, menu_category_id uuid, recipe_id uuid, stock_item_id uuid, updated_by_user_id uuid, menu_item_name varchar(255) not null, menu_item_type varchar(255) not null check ((menu_item_type in ('BEVERAGE','FOOD'))), package_type varchar(255) not null check ((package_type in ('PLATE','KILOGRAM','GRAM','LITTER','TEA_SPOON','SPOON','BOTTLE','HALF_BOTTLE','GLASS','SHORT','DOUBLE_SHORT','PACKET','DOZEN'))), status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))), primary key (id));

create table restaurants (tax_rate numeric(38,2), restaurant_code varchar(6) not null, hotel_branch_id uuid, hotel_id uuid not null, id uuid not null, restaurant_name varchar(255) not null, status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))), tin_number varchar(255) not null, primary key (id), constraint uk_restaurant_hotel_branch_name unique (hotel_branch_id, restaurant_name), constraint uk_restaurant_hotel_tin unique (hotel_id, tin_number), constraint uk_restaurant_hotel_code unique (hotel_id, restaurant_code));

create table table_bill_items (is_deleted boolean, line_total numeric(10,2) not null, transaction_quantity integer not null, unit_price_at_order_time numeric(10,2) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, voided_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, menu_master_id uuid, table_bill_id uuid, updated_by_user_id uuid, remarks varchar(255), status varchar(255) check ((status in ('ACTIVE','VOIDED'))), void_reason varchar(255), primary key (id));

create table table_bills (discount_amount numeric(10,2) not null, subtotal numeric(10,2) not null, tax_amount numeric(10,2) not null, total_amount numeric(10,2) not null, comped_at timestamp(6) with time zone, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, merged_into_bill_id uuid, split_from_bill_id uuid, table_master_id uuid, updated_by_user_id uuid, bill_no varchar(255) not null, bill_status varchar(255) not null check ((bill_status in ('OPEN','BILL_REQUESTED','PARTIALLY_PAID','PAID','COMPED','CANCELLED','ON_CREDIT'))), comp_authorized_by varchar(255), comp_reason varchar(255), primary key (id));

create table table_masters (table_capacity integer not null, hotel_id uuid not null, id uuid not null, restaurant_id uuid, record_status varchar(255) not null check ((record_status in ('ACTIVE','INACTIVE'))), table_number varchar(255) not null, table_status varchar(255) not null check ((table_status in ('AVAILABLE','OCCUPIED','BILLED'))), primary key (id), constraint uk_table_master_restaurant_name unique (restaurant_id, table_number));

alter table if exists menu_categories add constraint FKkx2gof9mxsye30ju5et6a865p foreign key (restaurant_id) references restaurants;

alter table if exists menu_masters add constraint FKnds43i4mfkn21x3q0m9r7ayqe foreign key (menu_category_id) references menu_categories;

alter table if exists restaurants add constraint FK184ur2ty4vs0jbucn85bie3kv foreign key (hotel_branch_id) references hotel_branches;

alter table if exists table_bill_items add constraint FKrh4dp87ft2to130tfgwj226ja foreign key (menu_master_id) references menu_masters;

alter table if exists table_bill_items add constraint FKj7xifiie8ikvaxe3xev49f5x7 foreign key (table_bill_id) references table_bills;

alter table if exists table_bills add constraint FKjp0m1vb4ciya07c4pi2vxeb1f foreign key (table_master_id) references table_masters;

alter table if exists table_masters add constraint FKkmy04yb93agd8lp29p7b94gq9 foreign key (restaurant_id) references restaurants;
