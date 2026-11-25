-- Staff and roles carry a plain hotel_id (they are not Hibernate-filtered: login must find a user before any tenant is known).
ALTER TABLE staffs ADD CONSTRAINT fk_staffs_hotel FOREIGN KEY (hotel_id) REFERENCES hotels (id);
ALTER TABLE roles  ADD CONSTRAINT fk_roles_hotel  FOREIGN KEY (hotel_id) REFERENCES hotels (id);

CREATE INDEX idx_staffs_hotel_branch ON staffs (hotel_id, hotel_branch_id);

-- A login name is HOTELCODE-username: code in uppercase, username lowercase (3-50 characters).
-- LoginNames.compose() builds it; this keeps a hand-written insert from breaking the login.
ALTER TABLE users
    ADD CONSTRAINT ck_users_login_name CHECK (username ~ '^[A-Z0-9]{2,10}-[a-z0-9][a-z0-9._-]{2,49}$');
