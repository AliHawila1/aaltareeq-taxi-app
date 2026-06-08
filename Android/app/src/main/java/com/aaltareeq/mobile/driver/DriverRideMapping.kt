package com.aaltareeq.mobile.driver

import com.aaltareeq.mobile.shared.data.DriverRideApiResponse

fun DriverRideApiResponse.toDriverRideModel(): DriverRide {
    return DriverRide(
        id = id,
        riderName = rider?.user?.fullName.orEmpty(),
        riderPhoneNumber = rider?.user?.phoneNumber.orEmpty(),
        driverName = driver?.user?.fullName.orEmpty(),
        pickupAddress = pickupAddress.orEmpty(),
        pickupLatitude = pickupLatitude,
        pickupLongitude = pickupLongitude,
        destinationAddress = destinationAddress.orEmpty(),
        destinationLatitude = destinationLatitude,
        destinationLongitude = destinationLongitude,
        riderCurrentLatitude = riderCurrentLatitude,
        riderCurrentLongitude = riderCurrentLongitude,
        driverCurrentLatitude = driverCurrentLatitude,
        driverCurrentLongitude = driverCurrentLongitude,
        fareAmount = fareAmount ?: 0.0,
        etaSeconds = etaSeconds,
        etaDistanceMeters = etaDistanceMeters,
        etaUpdatedAt = etaUpdatedAt,
        status = status.orEmpty(),
        driverRating = driverRating,
        requestedAt = requestedAt,
        completedAt = completedAt,
        cancelledAt = cancelledAt
    )
}
