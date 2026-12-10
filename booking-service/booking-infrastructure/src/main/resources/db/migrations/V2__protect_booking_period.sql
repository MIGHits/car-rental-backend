CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE bookings
    ADD CONSTRAINT valid_rental_period CHECK (rent_to > rent_from),
    ADD CONSTRAINT no_overlapping_active_bookings
        EXCLUDE USING gist (car_id WITH =, tsrange(rent_from, rent_to, '[)') WITH &&)
        WHERE (status IN ('PENDING', 'BOOKED', 'PAID', 'RENTED'));
