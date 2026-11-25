-- Rules the JPA entities cannot express.

-- Hotel codes prefix every login name (HOTELCODE-username): 2-10 uppercase letters or digits, no dash.
ALTER TABLE hotels
    ADD CONSTRAINT ck_hotels_hotel_code CHECK (hotel_code ~ '^[A-Z0-9]{2,10}$');

CREATE INDEX idx_hotel_branches_hotel_status ON hotel_branches (hotel_id, status);
