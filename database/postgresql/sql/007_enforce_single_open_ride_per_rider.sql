WITH latest_closed AS (
    SELECT
        rider_id,
        MAX(COALESCE(completed_at, cancelled_at, requested_at)) AS closed_at
    FROM rides
    WHERE status IN ('Completed', 'Cancelled')
    GROUP BY rider_id
)
UPDATE rides r
SET
    status = 'Cancelled',
    cancelled_at = COALESCE(r.cancelled_at, NOW())
FROM latest_closed lc
WHERE r.rider_id = lc.rider_id
    AND r.status IN ('Requested', 'Accepted', 'InProgress')
    AND r.requested_at <= lc.closed_at;

WITH ranked_open AS (
    SELECT
        id,
        ROW_NUMBER() OVER (PARTITION BY rider_id ORDER BY requested_at DESC, id DESC) AS row_number
    FROM rides
    WHERE status IN ('Requested', 'Accepted', 'InProgress')
)
UPDATE rides r
SET
    status = 'Cancelled',
    cancelled_at = COALESCE(r.cancelled_at, NOW())
FROM ranked_open ro
WHERE r.id = ro.id
    AND ro.row_number > 1;

CREATE UNIQUE INDEX IF NOT EXISTS ux_rides_one_open_ride_per_rider
ON rides(rider_id)
WHERE status IN ('Requested', 'Accepted', 'InProgress');
