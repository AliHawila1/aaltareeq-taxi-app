DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_riders_user_id'
    ) THEN
        ALTER TABLE riders ADD CONSTRAINT uq_riders_user_id UNIQUE (user_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_drivers_user_id'
    ) THEN
        ALTER TABLE drivers ADD CONSTRAINT uq_drivers_user_id UNIQUE (user_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_drivers_driver_license'
    ) THEN
        ALTER TABLE drivers ADD CONSTRAINT uq_drivers_driver_license UNIQUE (driver_license);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_payments_ride_id'
    ) THEN
        ALTER TABLE payments ADD CONSTRAINT uq_payments_ride_id UNIQUE (ride_id);
    END IF;

END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_users_email_normalized
ON users (LOWER(email))
WHERE email IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS ux_drivers_driver_license_normalized
ON drivers (LOWER(driver_license));

CREATE UNIQUE INDEX IF NOT EXISTS ux_vehicles_vehicle_number_normalized
ON vehicles (LOWER(vehicle_number));
