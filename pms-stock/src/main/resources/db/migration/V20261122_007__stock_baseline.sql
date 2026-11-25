-- Baseline for the stock module, generated from the JPA entities. Do not edit after it has been applied.

create table stock_balance (quantity_on_hand numeric(19,4) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, version bigint not null, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, item_id uuid not null, store_id uuid not null, updated_by_user_id uuid, primary key (id), unique (store_id, item_id));

create table stock_branch_settings (allow_negative_stock boolean not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, branch_id uuid not null, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, primary key (id), unique (branch_id));

create table stock_category (active boolean not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, parent_id uuid, updated_by_user_id uuid, code varchar(50) not null, name varchar(255) not null, primary key (id), constraint uk_stock_category_hotel_code unique (hotel_id, code));

create table stock_document (created_at timestamp(6) with time zone, posted_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone, counterpart_store_id uuid, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, posted_by uuid not null, store_id uuid not null, updated_by_user_id uuid, status varchar(20) not null check ((status in ('POSTED','REVERSED'))), document_type varchar(30) not null check ((document_type in ('RECEIPT','TRANSFER','ADJUSTMENT','WRITE_OFF','SUPPLIER_RETURN','CUSTOMER_RETURN','CONSUMPTION','OPENING_BALANCE'))), purpose varchar(30) check ((purpose in ('DISTRIBUTION','RETURN','DAMAGE_REPORT'))), document_no varchar(40) not null, external_reference varchar(255), note varchar(255), supplier_name varchar(255), primary key (id), constraint uk_stock_document_hotel_no unique (hotel_id, document_no));

create table stock_document_line (entered_quantity numeric(19,4) not null, quantity numeric(19,4) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, document_id uuid not null, entered_unit_id uuid not null, hotel_id uuid not null, id uuid not null, item_id uuid not null, updated_by_user_id uuid, primary key (id));

create table stock_document_sequence (created_at timestamp(6) with time zone, last_number bigint not null, updated_at timestamp(6) with time zone, branch_id uuid not null, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, document_type varchar(30) not null check ((document_type in ('RECEIPT','TRANSFER','ADJUSTMENT','WRITE_OFF','SUPPLIER_RETURN','CUSTOMER_RETURN','CONSUMPTION','OPENING_BALANCE'))), primary key (id), unique (branch_id, document_type));

create table stock_item (active boolean not null, reorder_level numeric(19,4), created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, base_unit_id uuid not null, category_id uuid not null, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, item_type varchar(20) not null check ((item_type in ('SELLABLE','CONSUMABLE','INGREDIENT'))), code varchar(50) not null, description varchar(255), name varchar(255) not null, primary key (id), constraint uk_stock_item_hotel_code unique (hotel_id, code));

create table stock_item_packaging (quantity_in_base_unit numeric(19,4) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, item_id uuid not null, unit_id uuid not null, updated_by_user_id uuid, primary key (id), unique (item_id, unit_id));

create table stock_movement (balance_after numeric(19,4) not null, quantity numeric(19,4) not null, created_at timestamp(6) with time zone, occurred_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone, created_by_user_id uuid, document_line_id uuid, hotel_id uuid not null, id uuid not null, item_id uuid not null, performed_by uuid not null, reversal_of_id uuid unique, source_id uuid, source_line_id uuid, store_id uuid not null, updated_by_user_id uuid, movement_type varchar(30) not null check ((movement_type in ('OPENING_BALANCE','RECEIPT','SALE','TRANSFER_OUT','TRANSFER_IN','ADJUSTMENT','DAMAGE_WRITE_OFF','SUPPLIER_RETURN','CUSTOMER_RETURN','CONSUMPTION'))), source_type varchar(30) check ((source_type in ('POS_SALE_LINE','TABLE_BILL_LINE'))), note varchar(255), reason varchar(255), primary key (id), check (quantity <> 0));

create table stock_recipe (active boolean not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, name varchar(255) not null, primary key (id));

create table stock_recipe_line (quantity numeric(19,4) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, ingredient_id uuid not null, recipe_id uuid not null, unit_id uuid not null, updated_by_user_id uuid, primary key (id), unique (recipe_id, ingredient_id));

create table stock_stocktake (approved_at timestamp(6) with time zone, created_at timestamp(6) with time zone, started_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, adjustment_document_id uuid, approved_by uuid, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, open_store_key uuid, started_by uuid, store_id uuid not null, updated_by_user_id uuid, status varchar(20) not null check ((status in ('DRAFT','COUNTING','SUBMITTED','APPROVED','CANCELLED'))), note varchar(255), primary key (id), unique (open_store_key));

create table stock_stocktake_line (counted_quantity numeric(19,4), expected_quantity numeric(19,4) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, item_id uuid not null, stocktake_id uuid not null, updated_by_user_id uuid, primary key (id), unique (stocktake_id, item_id));

create table stock_store (active boolean not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, branch_id uuid not null, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, main_store_key uuid, updated_by_user_id uuid, store_type varchar(20) not null check ((store_type in ('MAIN','DEPARTMENT','DAMAGED'))), code varchar(50) not null, name varchar(255) not null, primary key (id), unique (branch_id, code), unique (main_store_key));

create table stock_store_assignment (active boolean not null, is_default boolean not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_id uuid not null, id uuid not null, outlet_id uuid not null, store_id uuid not null, updated_by_user_id uuid, outlet_type varchar(30) not null check ((outlet_type in ('POS_TERMINAL','RESTAURANT','FRONT_OFFICE','HOUSEKEEPING'))), default_key varchar(80), primary key (id), unique (store_id, outlet_type, outlet_id), unique (default_key));

create table stock_unit_of_measure (factor_to_group_base numeric(19,6) not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, id uuid not null, updated_by_user_id uuid, code varchar(20) not null unique, unit_group varchar(20) not null check ((unit_group in ('COUNT','WEIGHT','VOLUME'))), name varchar(255) not null, primary key (id));

create index idx_balance_item on stock_balance (item_id);

create index idx_doc_store_time on stock_document (store_id, posted_at);

create index idx_mov_store_item_time on stock_movement (store_id, item_id, occurred_at);

create index idx_mov_source on stock_movement (source_type, source_id);

create index idx_mov_document_line on stock_movement (document_line_id);

create index idx_mov_item_time on stock_movement (item_id, occurred_at);

create index idx_mov_time on stock_movement (occurred_at);

create index idx_stocktake_store_status on stock_stocktake (store_id, status);

alter table if exists stock_balance add constraint FKoyl00j51lr6big54ld32a8w72 foreign key (item_id) references stock_item;

alter table if exists stock_balance add constraint FK8bh47sk512vi1s5c56jmfcl0k foreign key (store_id) references stock_store;

alter table if exists stock_branch_settings add constraint FKt21v7pmuv886h650j99rof9bn foreign key (branch_id) references hotel_branches;

alter table if exists stock_category add constraint FKan0xvmy2kojob2htkw3wkiwvs foreign key (parent_id) references stock_category;

alter table if exists stock_document add constraint FKger3vvgmfq5hpfkdui1eejut7 foreign key (counterpart_store_id) references stock_store;

alter table if exists stock_document add constraint FKh8380nc2y2q2879fecf4hd5xb foreign key (store_id) references stock_store;

alter table if exists stock_document_line add constraint FK6ypo8vnq6wq50nsnvb5q2k7s6 foreign key (document_id) references stock_document;

alter table if exists stock_document_line add constraint FKh812ac9pfkax1hehvt6ljpfub foreign key (entered_unit_id) references stock_unit_of_measure;

alter table if exists stock_document_line add constraint FKb1g6o2ox6t761rk8i5v32r31u foreign key (item_id) references stock_item;

alter table if exists stock_document_sequence add constraint FK9f3wtvoeysu02h4dsyx0104qi foreign key (branch_id) references hotel_branches;

alter table if exists stock_item add constraint FKd0wi4v5i07fm349kedaiwf717 foreign key (base_unit_id) references stock_unit_of_measure;

alter table if exists stock_item add constraint FKkj7gasvklanisj2s0uk5433c1 foreign key (category_id) references stock_category;

alter table if exists stock_item_packaging add constraint FK3hstgvhusqdu15jehqv9yp3v foreign key (item_id) references stock_item;

alter table if exists stock_item_packaging add constraint FKk6miml1jf5gi0lpfhpxx572cw foreign key (unit_id) references stock_unit_of_measure;

alter table if exists stock_movement add constraint FKdubg1tw7rsiras4dvk8dsk05v foreign key (document_line_id) references stock_document_line;

alter table if exists stock_movement add constraint FKchwhrjn1qitse2ml4dre8tgcd foreign key (item_id) references stock_item;

alter table if exists stock_movement add constraint FK4njhm54saa5aidgrbtla3k20g foreign key (reversal_of_id) references stock_movement;

alter table if exists stock_movement add constraint FK5gpsyro5pciylh9njhqlne14t foreign key (store_id) references stock_store;

alter table if exists stock_recipe_line add constraint FKm3ouvwh81b8tqjmvhlyqh3kkj foreign key (ingredient_id) references stock_item;

alter table if exists stock_recipe_line add constraint FKpvxl51cn91lklyoyugcgy8x7t foreign key (recipe_id) references stock_recipe;

alter table if exists stock_recipe_line add constraint FK9pr4u653yayflw4adh4bv616x foreign key (unit_id) references stock_unit_of_measure;

alter table if exists stock_stocktake add constraint FKsdxwjqjij78x0en3p0gocaos3 foreign key (adjustment_document_id) references stock_document;

alter table if exists stock_stocktake add constraint FKi1mdqa2hlyt1tgng5skjcto6p foreign key (store_id) references stock_store;

alter table if exists stock_stocktake_line add constraint FKjopy0t0k9aoxfd84954xp8yvy foreign key (item_id) references stock_item;

alter table if exists stock_stocktake_line add constraint FKku614nd9a1uegmp0rxl04sape foreign key (stocktake_id) references stock_stocktake;

alter table if exists stock_store add constraint FK5w6sgdkd4j4shvcctvgwj74yb foreign key (branch_id) references hotel_branches;

alter table if exists stock_store_assignment add constraint FK6om7gs7ln97gd4rsanentol40 foreign key (store_id) references stock_store;
