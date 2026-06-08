WITH ranked_driver_open AS (
    SELECT
        id,
        ROW_NUMBER() OVER (PARTITION BY driver_id ORDER BY requested_at DESC, id DESC) AS row_number
    FROM rides
    WHERE driver_id IS NOT NULL
        AND status IN ('Requested', 'Accepted', 'InProgress')
)
UPDATE rides r
SET
    status = 'Cancelled',
    cancelled_at = COALESCE(r.cancelled_at, NOW())
FROM ranked_driver_open ro
WHERE r.id = ro.id
    AND ro.row_number > 1;

CREATE UNIQUE INDEX IF NOT EXISTS ux_rides_one_open_ride_per_driver
ON rides(driver_id)
WHERE driver_id IS NOT NULL
    AND status IN ('Requested', 'Accepted', 'InProgress');
