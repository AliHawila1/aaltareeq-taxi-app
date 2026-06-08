package com.aaltareeq.mobile.shared.data

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ApiService {
    @POST("api/auth/login")
    fun login(@Body request: LoginApiRequest): Call<AuthApiResponse>

    @POST("api/auth/register")
    fun register(@Body request: RegisterApiRequest): Call<AuthApiResponse>

    @POST("api/rides")
    fun createRide(@Body request: CreateRideApiRequest): Call<DriverRideApiResponse>

    @GET("api/rides/active")
    fun getActiveRide(): Call<DriverRideApiResponse>

    @GET("api/rides/pending-rating")
    fun getPendingRatingRide(): Call<DriverRideApiResponse>

    @GET("api/rides/history")
    fun getRideHistory(): Call<List<DriverRideApiResponse>>

    @PUT("api/auth/profile")
    fun updateProfile(@Body request: UpdateProfileApiRequest): Call<AuthApiResponse>

    @PUT("api/rides/{rideId}/rider-location")
    fun updateRiderLocation(
        @Path("rideId") rideId: String,
        @Body request: LocationUpdateApiRequest
    ): Call<DriverRideApiResponse>

    @PUT("api/rides/{rideId}/driver-location")
    fun updateDriverLocation(
        @Path("rideId") rideId: String,
        @Body request: LocationUpdateApiRequest
    ): Call<DriverRideApiResponse>

    @POST("api/rides/{rideId}/rating")
    fun rateDriver(
        @Path("rideId") rideId: String,
        @Body request: RateDriverApiRequest
    ): Call<DriverRideApiResponse>

    @PUT("api/drivers/me/status")
    fun setDriverStatus(@Body request: SetDriverStatusApiRequest): Call<Unit>

    @GET("api/drivers/me")
    fun getDriverProfile(): Call<DriverProfileApiResponse>

    @GET("api/drivers/me/requests")
    fun getRideRequests(): Call<List<DriverRideApiResponse>>

    @GET("api/drivers/me/history")
    fun getDriverRideHistory(): Call<List<DriverRideApiResponse>>

    @POST("api/rides/{rideId}/accept")
    fun acceptRide(@Path("rideId") rideId: String): Call<DriverRideApiResponse>

    @POST("api/rides/{rideId}/start")
    fun startRide(@Path("rideId") rideId: String): Call<DriverRideApiResponse>

    @POST("api/rides/{rideId}/complete")
    fun completeRide(@Path("rideId") rideId: String): Call<DriverRideApiResponse>

    @POST("api/rides/{rideId}/cancel")
    fun cancelRide(@Path("rideId") rideId: String): Call<DriverRideApiResponse>

    @PUT("api/notifications/device-token")
    fun setDeviceToken(@Body request: SetDeviceTokenApiRequest): Call<Unit>
}

interface GoogleRoutesApiService {
    @Headers("X-Goog-FieldMask: routes.polyline.encodedPolyline")
    @POST("directions/v2:computeRoutes")
    fun computeRoutes(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Body request: GoogleRoutesApiRequest
    ): Call<GoogleRoutesApiResponse>
}

data class LoginApiRequest(
    val identifier: String,
    val password: String,
    val role: String
)

data class RegisterApiRequest(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val password: String,
    val role: String,
    val driverLicense: String,
    val vehicleType: String,
    val vehicleNumber: String
)

data class AuthApiResponse(
    val token: String,
    val userId: String,
    val role: String,
    val fullName: String,
    val phoneNumber: String?
)

data class UpdateProfileApiRequest(
    val fullName: String,
    val phoneNumber: String?
)

data class CreateRideApiRequest(
    val pickupAddress: String,
    val pickupLatitude: Double,
    val pickupLongitude: Double,
    val destinationAddress: String,
    val destinationLatitude: Double,
    val destinationLongitude: Double
)

data class SetDriverStatusApiRequest(
    val status: String,
    val latitude: Double?,
    val longitude: Double?
)

data class LocationUpdateApiRequest(
    val latitude: Double,
    val longitude: Double
)

data class RateDriverApiRequest(
    val rating: Int
)

data class DriverRideApiResponse(
    val id: String,
    val rider: RiderApiResponse?,
    val driver: DriverProfileApiResponse?,
    val pickupAddress: String?,
    val pickupLatitude: Double,
    val pickupLongitude: Double,
    val destinationAddress: String?,
    val destinationLatitude: Double,
    val destinationLongitude: Double,
    val riderCurrentLatitude: Double?,
    val riderCurrentLongitude: Double?,
    val driverCurrentLatitude: Double?,
    val driverCurrentLongitude: Double?,
    val fareAmount: Double?,
    val etaSeconds: Int?,
    val etaDistanceMeters: Int?,
    val etaUpdatedAt: String?,
    val status: String?,
    val driverRating: Int?,
    val requestedAt: String?,
    val completedAt: String?,
    val cancelledAt: String?
)

data class RiderApiResponse(
    val user: UserApiResponse?
)

data class DriverProfileApiResponse(
    val id: String?,
    val user: UserApiResponse?,
    val vehicles: List<VehicleApiResponse>?,
    val availabilityStatus: String?,
    val totalTrips: Int?,
    val averageRating: Double?,
    val ratingCount: Int?
)

data class VehicleApiResponse(
    val vehicleType: String?,
    val vehicleNumber: String?
)

data class UserApiResponse(
    val fullName: String?,
    val phoneNumber: String?
)

data class SetDeviceTokenApiRequest(
    val token: String
)

data class GoogleRoutesApiRequest(
    val origin: GoogleRouteWaypoint,
    val destination: GoogleRouteWaypoint,
    val intermediates: List<GoogleRouteWaypoint>,
    val travelMode: String = "DRIVE",
    val routingPreference: String = "TRAFFIC_AWARE",
    val polylineQuality: String = "HIGH_QUALITY"
)

data class GoogleRouteWaypoint(
    val location: GoogleRouteLocation
)

data class GoogleRouteLocation(
    val latLng: GoogleRouteLatLng
)

data class GoogleRouteLatLng(
    val latitude: Double,
    val longitude: Double
)

data class GoogleRoutesApiResponse(
    val routes: List<GoogleRouteResponse>?
)

data class GoogleRouteResponse(
    val polyline: GoogleRoutePolyline?
)

data class GoogleRoutePolyline(
    val encodedPolyline: String?
)
