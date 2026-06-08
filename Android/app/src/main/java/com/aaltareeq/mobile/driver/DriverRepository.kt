package com.aaltareeq.mobile.driver

import com.aaltareeq.mobile.shared.data.ApiClient
import com.aaltareeq.mobile.shared.data.DriverRideApiResponse
import com.aaltareeq.mobile.shared.data.LocationUpdateApiRequest
import com.aaltareeq.mobile.shared.data.SetDriverStatusApiRequest

class DriverRepository {
    fun getProfile(
        onSuccess: (DriverProfile) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getDriverProfile().execute()
                if (response.isSuccessful) {
                    val profile = response.body()
                    if (profile == null) {
                        onError("Driver profile returned an empty response.")
                    } else {
                        onSuccess(
                            DriverProfile(
                                averageRating = profile.averageRating,
                                ratingCount = profile.ratingCount ?: 0,
                                totalTrips = profile.totalTrips ?: 0,
                                availabilityStatus = profile.availabilityStatus
                            )
                        )
                    }
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load driver profile."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load driver profile."))
            }
        }.start()
    }

    fun setStatus(
        status: DriverStatus,
        latitude: Double?,
        longitude: Double?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.setDriverStatus(
                    SetDriverStatusApiRequest(
                        status = status.name,
                        latitude = latitude,
                        longitude = longitude
                    )
                ).execute()
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to update driver status."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to update driver status."))
            }
        }.start()
    }

    fun getRideRequests(
        onSuccess: (List<DriverRide>) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getRideRequests().execute()
                if (response.isSuccessful) {
                    onSuccess(response.body().orEmpty().map { it.toDriverRide() })
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load ride requests."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load ride requests."))
            }
        }.start()
    }

    fun getRideHistory(
        onSuccess: (List<DriverRide>) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getDriverRideHistory().execute()
                if (response.isSuccessful) {
                    onSuccess(response.body().orEmpty().map { it.toDriverRide() })
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load trip history."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load trip history."))
            }
        }.start()
    }

    fun getActiveRide(
        onSuccess: (DriverRide?) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getActiveRide().execute()
                if (response.isSuccessful) {
                    onSuccess(response.body()?.toDriverRide())
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load active trip."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load active trip."))
            }
        }.start()
    }

    fun acceptRide(
        rideId: String,
        onSuccess: (DriverRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.acceptRide(rideId).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toDriverRide()) }
                        ?: onError("Accept ride returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to accept ride."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to accept ride."))
            }
        }.start()
    }

    fun completeRide(
        rideId: String,
        onSuccess: (DriverRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.completeRide(rideId).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toDriverRide()) }
                        ?: onError("Complete ride returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to mark ride as paid."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to mark ride as paid."))
            }
        }.start()
    }

    fun startRide(
        rideId: String,
        onSuccess: (DriverRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.startRide(rideId).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toDriverRide()) }
                        ?: onError("Start ride returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to start ride."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to start ride."))
            }
        }.start()
    }

    fun updateDriverLocation(
        rideId: String,
        latitude: Double,
        longitude: Double,
        onSuccess: (DriverRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.updateDriverLocation(
                    rideId,
                    LocationUpdateApiRequest(latitude, longitude)
                ).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toDriverRide()) }
                        ?: onError("Location update returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to update driver location."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to update driver location."))
            }
        }.start()
    }

    private fun DriverRideApiResponse.toDriverRide(): DriverRide {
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
}

enum class DriverStatus {
    Offline,
    Online
}

data class DriverRide(
    val id: String,
    val riderName: String,
    val riderPhoneNumber: String,
    val driverName: String,
    val pickupAddress: String,
    val pickupLatitude: Double,
    val pickupLongitude: Double,
    val destinationAddress: String,
    val destinationLatitude: Double,
    val destinationLongitude: Double,
    val riderCurrentLatitude: Double?,
    val riderCurrentLongitude: Double?,
    val driverCurrentLatitude: Double?,
    val driverCurrentLongitude: Double?,
    val fareAmount: Double,
    val etaSeconds: Int?,
    val etaDistanceMeters: Int?,
    val etaUpdatedAt: String?,
    val status: String,
    val driverRating: Int?,
    val requestedAt: String?,
    val completedAt: String?,
    val cancelledAt: String?
)

data class DriverProfile(
    val averageRating: Double?,
    val ratingCount: Int,
    val totalTrips: Int,
    val availabilityStatus: String?
)
