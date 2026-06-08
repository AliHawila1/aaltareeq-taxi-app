UPDATE rides
SET fare_amount = ROUND((
    6371 * 2 * ASIN(SQRT(
        POWER(SIN(RADIANS((destination_latitude - pickup_latitude)::double precision) / 2), 2)
        + COS(RADIANS(pickup_latitude::double precision))
        * COS(RADIANS(destination_latitude::double precision))
        * POWER(SIN(RADIANS((destination_longitude - pickup_longitude)::double precision) / 2), 2)
    )) * 150000
)::numeric, 0);

UPDATE payments
SET amount = rides.fare_amount
FROM rides
WHERE payments.ride_id = rides.id;
