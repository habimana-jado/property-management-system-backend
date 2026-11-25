-- Baseline for the property module, generated from the JPA entities. Do not edit after it has been applied.

create table hotel_branches (hotel_id uuid not null, id uuid not null, contact_number1 varchar(255), contact_number2 varchar(255), location varchar(255) not null, name varchar(255) not null, status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))), primary key (id), constraint uk_hotel_branch_hotel_name unique (hotel_id, name));

create table hotels (hotel_code varchar(10) not null unique, id uuid not null, email varchar(255) not null unique, hotel_name varchar(255) not null, logo_url varchar(255), slogan varchar(255), status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))), website_url varchar(255), primary key (id), constraint uk_hotel_name unique (hotel_name));

alter table if exists hotel_branches add constraint FKsjiaunwcvubs4cp9h958kirdj foreign key (hotel_id) references hotels;
