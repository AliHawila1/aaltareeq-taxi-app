ALTER TABLE rides
    ADD COLUMN IF NOT EXISTS rider_current_latitude NUMERIC(10, 7),
    ADD COLUMN IF NOT EXISTS rider_current_longitude NUMERIC(10, 7),
    ADD COLUMN IF NOT EXISTS driver_current_latitude NUMERIC(10, 7),
    ADD COLUMN IF NOT EXISTS driver_current_longitude NUMERIC(10, 7),
    ADD COLUMN IF NOT EXISTS driver_rating INTEGER CHECK (driver_rating BETWEEN 1 AND 5),
    ADD COLUMN IF NOT EXISTS driver_rated_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS ix_rides_driver_rating ON rides(driver_rating);
