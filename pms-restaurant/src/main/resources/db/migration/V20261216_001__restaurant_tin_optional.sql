-- The TIN is optional (small restaurants may have none) and one hotel's restaurants may share the business TIN.
alter table restaurants drop constraint if exists uk_restaurant_hotel_tin;
alter table restaurants alter column tin_number drop not null;
