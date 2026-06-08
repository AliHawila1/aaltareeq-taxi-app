package com.aaltareeq.mobile.shared.data

import com.aaltareeq.mobile.BuildConfig
import com.google.android.gms.maps.model.LatLng

class RoutesRepository {
    fun fetchRoute(
        origin: LatLng,
        destination: LatLng,
        intermediates: List<LatLng> = emptyList()
    ): Result<List<LatLng>> = runCatching {
        val response = ApiClient.googleRoutesService.computeRoutes(
            apiKey = BuildConfig.GOOGLE_ROUTES_API_KEY,
            request = buildRequestBody(origin, destination, intermediates)
        ).execute()

        if (!response.isSuccessful) {
            error(ApiClient.errorMessage(response, "Routes API failed with HTTP ${response.code()}."))
        }

        val encodedPolyline = response.body()
            ?.routes
            ?.firstOrNull()
            ?.polyline
            ?.encodedPolyline
            ?: error("Routes API returned no polyline.")

        decodePolyline(encodedPolyline)
    }

    private fun buildRequestBody(
        origin: LatLng,
        destination: LatLng,
        intermediates: List<LatLng>
    ): GoogleRoutesApiRequest {
        return GoogleRoutesApiRequest(
            origin = waypoint(origin),
            destination = waypoint(destination),
            intermediates = intermediates.map(::waypoint)
        )
    }

    private fun waypoint(point: LatLng): GoogleRouteWaypoint {
        return GoogleRouteWaypoint(
            location = GoogleRouteLocation(
                latLng = GoogleRouteLatLng(
                    latitude = point.latitude,
                    longitude = point.longitude
                )
            )
        )
    }

    private fun decodePolyline(encoded: String): List<LatLng> {
        val points = mutableListOf<LatLng>()
        var index = 0
        var latitude = 0
        var longitude = 0

        while (index < encoded.length) {
            val latitudeResult = decodeNextValue(encoded, index)
            index = latitudeResult.nextIndex
            latitude += latitudeResult.delta

            val longitudeResult = decodeNextValue(encoded, index)
            index = longitudeResult.nextIndex
            longitude += longitudeResult.delta

            points.add(LatLng(latitude / 1E5, longitude / 1E5))
        }

        return points
    }

    private fun decodeNextValue(encoded: String, startIndex: Int): PolylineValue {
        var index = startIndex
        var shift = 0
        var result = 0
        var byte: Int

        do {
            byte = encoded[index++].code - 63
            result = result or ((byte and 0x1f) shl shift)
            shift += 5
        } while (byte >= 0x20)

        val delta = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        return PolylineValue(delta, index)
    }

    private data class PolylineValue(
        val delta: Int,
        val nextIndex: Int
    )
}
