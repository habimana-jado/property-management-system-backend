-- Baseline for the auth module, generated from the JPA entities. Do not edit after it has been applied.

create table permissions (id uuid not null, code varchar(100) not null unique, description varchar(255) not null, primary key (id));

create table platform_operators (enabled boolean not null, must_change_password boolean default false not null, created_at timestamp(6) with time zone, last_login_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, id uuid not null, updated_by_user_id uuid, role varchar(30) not null check ((role in ('PLATFORM_ADMIN','PLATFORM_SUPPORT'))), username varchar(100) not null unique, full_name varchar(150) not null, password_hash varchar(255) not null, primary key (id));

create table role_permissions (permission_id uuid not null, role_id uuid not null, primary key (permission_id, role_id));

create table roles (system_defined boolean not null, hotel_id uuid not null, id uuid not null, name varchar(50) not null, description varchar(255), primary key (id), constraint uk_role_hotel_name unique (hotel_id, name));

create table staffs (hire_date date not null, created_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, hotel_branch_id uuid, hotel_id uuid not null, id uuid not null, updated_by_user_id uuid, contact_number varchar(30), first_name varchar(100) not null, last_name varchar(100) not null, position varchar(100), email varchar(150), primary key (id));

create table user_roles (role_id uuid not null, user_id uuid not null, primary key (role_id, user_id));

create table users (account_locked boolean not null, enabled boolean not null, must_change_password boolean default false not null, created_at timestamp(6) with time zone, last_login_at timestamp(6) with time zone, password_changed_at timestamp(6) with time zone, updated_at timestamp(6) with time zone, created_by_user_id uuid, id uuid not null, staff_id uuid not null unique, updated_by_user_id uuid, username varchar(100) not null unique, password_hash varchar(255) not null, primary key (id));

alter table if exists role_permissions add constraint FKegdk29eiy7mdtefy5c7eirr6e foreign key (permission_id) references permissions;

alter table if exists role_permissions add constraint FKn5fotdgk8d1xvo8nav9uv3muc foreign key (role_id) references roles;

alter table if exists user_roles add constraint FKh8ciramu9cc9q3qcqiv4ue8a6 foreign key (role_id) references roles;

alter table if exists user_roles add constraint FKhfh9dx7w3ubf1co1vdev94g3f foreign key (user_id) references users;

alter table if exists users add constraint FK1sikw0vt59jx7n41o797ooiv5 foreign key (staff_id) references staffs;
