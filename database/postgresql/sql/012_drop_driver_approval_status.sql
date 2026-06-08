DROP INDEX IF EXISTS ix_drivers_approval_availability;

ALTER TABLE drivers
DROP COLUMN IF EXISTS approval_status;

CREATE INDEX IF NOT EXISTS ix_drivers_availability
ON drivers(availability_status);
