CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) UNIQUE,
    phone_number VARCHAR(30) UNIQUE,
    password_hash VARCHAR(500) NOT NULL,
    firebase_device_token VARCHAR(500),
    role VARCHAR(30) NOT NULL CHECK (role IN ('Rider', 'Driver', 'Admin')),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ
);

CREATE TABLE riders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE admins (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE drivers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    driver_license VARCHAR(100) NOT NULL UNIQUE,
    availability_status VARCHAR(30) NOT NULL DEFAULT 'Offline'
        CHECK (availability_status IN ('Offline', 'Online', 'Busy')),
    current_latitude NUMERIC(10, 7),
    current_longitude NUMERIC(10, 7),
    total_trips INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE vehicles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id UUID NOT NULL REFERENCES drivers(id),
    vehicle_type VARCHAR(80) NOT NULL,
    vehicle_number VARCHAR(80) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE rides (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rider_id UUID NOT NULL REFERENCES riders(id),
    driver_id UUID REFERENCES drivers(id),
    pickup_address VARCHAR(500) NOT NULL,
    pickup_latitude NUMERIC(10, 7) NOT NULL,
    pickup_longitude NUMERIC(10, 7) NOT NULL,
    destination_address VARCHAR(500) NOT NULL,
    destination_latitude NUMERIC(10, 7) NOT NULL,
    destination_longitude NUMERIC(10, 7) NOT NULL,
    rider_current_latitude NUMERIC(10, 7),
    rider_current_longitude NUMERIC(10, 7),
    driver_current_latitude NUMERIC(10, 7),
    driver_current_longitude NUMERIC(10, 7),
    fare_amount NUMERIC(18, 2) NOT NULL,
    eta_seconds INTEGER,
    eta_distance_meters INTEGER,
    eta_updated_at TIMESTAMPTZ,
    status VARCHAR(30) NOT NULL DEFAULT 'Requested'
        CHECK (status IN ('Requested', 'Accepted', 'InProgress', 'Completed', 'Cancelled')),
    driver_rating INTEGER CHECK (driver_rating BETWEEN 1 AND 5),
    driver_rated_at TIMESTAMPTZ,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    accepted_at TIMESTAMPTZ,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ
);

CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ride_id UUID NOT NULL UNIQUE REFERENCES rides(id),
    method VARCHAR(30) NOT NULL DEFAULT 'Cash' CHECK (method = 'Cash'),
    status VARCHAR(30) NOT NULL DEFAULT 'Pending' CHECK (status IN ('Pending', 'Paid')),
    amount NUMERIC(18, 2) NOT NULL,
    paid_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id),
    title VARCHAR(150) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX ix_rides_status ON rides(status);
CREATE INDEX ix_rides_driver_id_status ON rides(driver_id, status);
CREATE INDEX ix_rides_completed_at ON rides(completed_at);
CREATE INDEX ix_rides_driver_rating ON rides(driver_rating);
CREATE UNIQUE INDEX ux_rides_one_open_ride_per_rider
ON rides(rider_id)
WHERE status IN ('Requested', 'Accepted', 'InProgress');
CREATE UNIQUE INDEX ux_rides_one_open_ride_per_driver
ON rides(driver_id)
WHERE driver_id IS NOT NULL
    AND status IN ('Requested', 'Accepted', 'InProgress');
CREATE INDEX ix_drivers_availability ON drivers(availability_status);
CREATE UNIQUE INDEX ux_users_email_normalized ON users (LOWER(email)) WHERE email IS NOT NULL;
CREATE UNIQUE INDEX ux_drivers_driver_license_normalized ON drivers (LOWER(driver_license));
CREATE UNIQUE INDEX ux_vehicles_vehicle_number_normalized ON vehicles (LOWER(vehicle_number));
