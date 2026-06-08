package com.aaltareeq.mobile.rider

import com.aaltareeq.mobile.shared.data.DriverRideApiResponse

fun DriverRideApiResponse.toRiderRideModel(): RiderRide {
    return RiderRide(
        id = id,
        driverName = driver?.user?.fullName.orEmpty(),
        driverPhoneNumber = driver?.user?.phoneNumber.orEmpty(),
        pickupLatitude = pickupLatitude,
        pickupLongitude = pickupLongitude,
        pickupAddress = pickupAddress.orEmpty(),
        destinationLatitude = destinationLatitude,
        destinationLongitude = destinationLongitude,
        destinationAddress = destinationAddress.orEmpty(),
        riderCurrentLatitude = riderCurrentLatitude,
        riderCurrentLongitude = riderCurrentLongitude,
        driverCurrentLatitude = driverCurrentLatitude,
        driverCurrentLongitude = driverCurrentLongitude,
        fareAmount = fareAmount,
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
