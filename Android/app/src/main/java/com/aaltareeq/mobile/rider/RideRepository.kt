package com.aaltareeq.mobile.rider

import com.aaltareeq.mobile.shared.data.ApiClient
import com.aaltareeq.mobile.shared.data.CreateRideApiRequest
import com.aaltareeq.mobile.shared.data.DriverRideApiResponse
import com.aaltareeq.mobile.shared.data.LocationUpdateApiRequest
import com.aaltareeq.mobile.shared.data.RateDriverApiRequest

class RideRepository {
    fun createRide(
        request: CreateRideRequest,
        onSuccess: (RiderRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.createRide(
                    CreateRideApiRequest(
                        pickupAddress = request.pickupAddress,
                        pickupLatitude = request.pickupLatitude,
                        pickupLongitude = request.pickupLongitude,
                        destinationAddress = request.destinationAddress,
                        destinationLatitude = request.destinationLatitude,
                        destinationLongitude = request.destinationLongitude
                    )
                ).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toRiderRide()) }
                        ?: onError("Create ride returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to create ride."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to create ride."))
            }
        }.start()
    }

    fun getActiveRide(
        onSuccess: (RiderRide?) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getActiveRide().execute()
                if (response.isSuccessful) {
                    onSuccess(response.body()?.toRiderRide())
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load active ride."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load active ride."))
            }
        }.start()
    }

    fun getPendingRatingRide(
        onSuccess: (RiderRide?) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getPendingRatingRide().execute()
                if (response.isSuccessful) {
                    onSuccess(response.body()?.toRiderRide())
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load pending rating."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load pending rating."))
            }
        }.start()
    }

    fun getRideHistory(
        onSuccess: (List<RiderRide>) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.getRideHistory().execute()
                if (response.isSuccessful) {
                    onSuccess(response.body()?.map { it.toRiderRide() }.orEmpty())
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to load ride history."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to load ride history."))
            }
        }.start()
    }

    fun updateRiderLocation(
        rideId: String,
        latitude: Double,
        longitude: Double,
        onSuccess: (RiderRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.updateRiderLocation(
                    rideId,
                    LocationUpdateApiRequest(latitude, longitude)
                ).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toRiderRide()) }
                        ?: onError("Location update returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to update rider location."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to update rider location."))
            }
        }.start()
    }

    fun cancelRide(
        rideId: String,
        onSuccess: (RiderRide) -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.cancelRide(rideId).execute()
                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toRiderRide()) }
                        ?: onError("Cancel ride returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to cancel ride."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to cancel ride."))
            }
        }.start()
    }

    fun rateDriver(
        rideId: String,
        rating: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        Thread {
            try {
                val response = ApiClient.service.rateDriver(rideId, RateDriverApiRequest(rating)).execute()
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to save rating."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to save rating."))
            }
        }.start()
    }

    private fun DriverRideApiResponse.toRiderRide(): RiderRide {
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
}

data class CreateRideRequest(
    val pickupAddress: String,
    val pickupLatitude: Double,
    val pickupLongitude: Double,
    val destinationAddress: String,
    val destinationLatitude: Double,
    val destinationLongitude: Double
)

data class RiderRide(
    val id: String,
    val driverName: String,
    val driverPhoneNumber: String,
    val pickupLatitude: Double,
    val pickupLongitude: Double,
    val pickupAddress: String,
    val destinationLatitude: Double,
    val destinationLongitude: Double,
    val destinationAddress: String,
    val riderCurrentLatitude: Double?,
    val riderCurrentLongitude: Double?,
    val driverCurrentLatitude: Double?,
    val driverCurrentLongitude: Double?,
    val fareAmount: Double?,
    val etaSeconds: Int?,
    val etaDistanceMeters: Int?,
    val etaUpdatedAt: String?,
    val status: String,
    val driverRating: Int?,
    val requestedAt: String?,
    val completedAt: String?,
    val cancelledAt: String?
)
