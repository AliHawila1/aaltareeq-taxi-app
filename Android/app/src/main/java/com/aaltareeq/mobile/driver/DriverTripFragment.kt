package com.aaltareeq.mobile.driver

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Color
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.driver.toDriverRideModel
import com.aaltareeq.mobile.shared.data.RideRealtimeClient
import com.aaltareeq.mobile.shared.data.RoutesRepository
import com.aaltareeq.mobile.shared.ui.PhoneDialer
import com.aaltareeq.mobile.shared.ui.RideTextFormatter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions

class DriverTripFragment : Fragment(R.layout.fragment_driver_trip) {
    private var googleMap: GoogleMap? = null
    private val defaultMapLocation = LatLng(33.8938, 35.5018)
    private val routesRepository = RoutesRepository()
    private val driverRepository = DriverRepository()
    private val locationUpdatesHandler = Handler(Looper.getMainLooper())
    private var locationUpdateRunnable: Runnable? = null
    private var riderLiveMarker: Marker? = null
    private var driverLiveMarker: Marker? = null
    private var latestDriverLocation: LatLng? = null
    private var rideStatus: String = "Accepted"
    private var routeMode: String? = null
    private var realtimeClient: RideRealtimeClient? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showDriverLocation()
        } else {
            showLocationUnavailable()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        rideStatus = rideStatus()
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    returnToDashboard()
                }
            }
        )

        view.findViewById<Button>(R.id.backToDashboardButton).setOnClickListener {
            returnToDashboard()
        }

        view.findViewById<Button>(R.id.markPaidButton).setOnClickListener { button ->
            markRidePaid(button as Button)
        }

        view.findViewById<Button>(R.id.pickedUpRiderButton).setOnClickListener { button ->
            startRideToDestination(button as Button)
        }

        updateActionButtons()
        setEta(rideStatus, initialEtaSeconds())
        bindRiderCall(view)
        connectLiveRideUpdates()

        val mapFragment = childFragmentManager.findFragmentById(R.id.driverTripMap) as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also { fragment ->
                childFragmentManager.commit {
                    setReorderingAllowed(true)
                    replace(R.id.driverTripMap, fragment)
                }
            }

        mapFragment.getMapAsync { map ->
            googleMap = map
            configureMap(map)
            requestLocationIfNeeded()
            if (rideStatus == "InProgress") {
                showDestinationRoute()
            } else {
                setRouteStatus(getString(R.string.go_to_rider))
            }
            startTripLocationUpdates()
        }
    }

    override fun onDestroyView() {
        locationUpdateRunnable?.let(locationUpdatesHandler::removeCallbacks)
        locationUpdateRunnable = null
        realtimeClient?.disconnect()
        realtimeClient = null
        super.onDestroyView()
    }

    private fun markRidePaid(button: Button) {
        val rideId = rideId()
        if (rideId == null) {
            Toast.makeText(requireContext(), R.string.route_unavailable, Toast.LENGTH_SHORT).show()
            return
        }

        button.isEnabled = false
        driverRepository.completeRide(
            rideId = rideId,
            onSuccess = {
                activity?.runOnUiThread {
                    ActiveTripSession.activeRide = null
                    Toast.makeText(requireContext(), R.string.ride_marked_paid, Toast.LENGTH_LONG).show()
                    returnToDashboard()
                }
            },
            onError = { message ->
                activity?.runOnUiThread {
                    button.isEnabled = true
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun startRideToDestination(button: Button) {
        val rideId = rideId()
        if (rideId == null) {
            Toast.makeText(requireContext(), R.string.route_unavailable, Toast.LENGTH_SHORT).show()
            return
        }

        button.isEnabled = false
        driverRepository.startRide(
            rideId = rideId,
            onSuccess = { ride ->
                activity?.runOnUiThread {
                    rideStatus = ride.status
                    ActiveTripSession.activeRide = ride
                    setEta(ride)
                    updateActionButtons()
                    showDestinationRoute()
                    Toast.makeText(requireContext(), R.string.trip_in_progress, Toast.LENGTH_SHORT).show()
                }
            },
            onError = { message ->
                activity?.runOnUiThread {
                    button.isEnabled = true
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun returnToDashboard() {
        realtimeClient?.disconnect()
        realtimeClient = null
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, DriverDashboardFragment())
        }
    }

    @SuppressLint("MissingPermission")
    private fun configureMap(map: GoogleMap) {
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = true

        if (hasFineLocationPermission()) {
            map.isMyLocationEnabled = true
        }
    }

    private fun requestLocationIfNeeded() {
        if (hasFineLocationPermission()) {
            showDriverLocation()
        } else {
            setRouteStatus(getString(R.string.location_permission_needed))
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    private fun showDriverLocation() {
        val map = googleMap ?: return
        if (!hasFineLocationPermission()) {
            showLocationUnavailable()
            return
        }

        map.isMyLocationEnabled = true
        if (routeMode == null) {
            setRouteStatus(getString(R.string.location_loading))
        }

        val fusedLocationProvider = LocationServices.getFusedLocationProviderClient(requireActivity())
        fusedLocationProvider.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location == null) {
                    showLocationUnavailable()
                    return@addOnSuccessListener
                }

                val driverLocation = LatLng(location.latitude, location.longitude)
                latestDriverLocation = driverLocation
                updateDriverLiveMarker(driverLocation)
                publishDriverLocation(driverLocation)
                if (hasAcceptedRide() && rideStatus == "Accepted" && routeMode != "to_rider") {
                    showRouteToRider(driverLocation)
                } else if (!hasAcceptedRide()) {
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(driverLocation, 16f))
                    setRouteStatus(getString(R.string.showing_current_location))
                }
            }
            .addOnFailureListener {
                showLocationUnavailable()
            }
    }

    private fun showLocationUnavailable() {
        latestDriverLocation = defaultMapLocation
        googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultMapLocation, 12f))
        if (hasAcceptedRide() && rideStatus == "Accepted") {
            showRouteToRider(defaultMapLocation)
        } else {
            setRouteStatus(getString(R.string.location_unavailable))
        }
    }

    private fun showRouteToRider(driverLocation: LatLng = latestDriverLocation ?: defaultMapLocation) {
        val pickup = pickupLocation() ?: return
        drawDrivingRoute(
            mode = "to_rider",
            origin = driverLocation,
            destination = pickup,
            originTitle = getString(R.string.driver_current_location),
            destinationTitle = getString(R.string.pickup_marker),
            originHue = BitmapDescriptorFactory.HUE_AZURE,
            destinationHue = BitmapDescriptorFactory.HUE_GREEN,
            successText = getString(R.string.route_to_rider_ready)
        )
    }

    private fun showDestinationRoute() {
        val pickup = pickupLocation() ?: return
        val destination = destinationLocation() ?: return
        drawDrivingRoute(
            mode = "to_destination",
            origin = pickup,
            destination = destination,
            originTitle = getString(R.string.pickup_marker),
            destinationTitle = getString(R.string.destination_marker),
            originHue = BitmapDescriptorFactory.HUE_GREEN,
            destinationHue = BitmapDescriptorFactory.HUE_RED,
            successText = getString(R.string.route_to_destination_ready)
        )
    }

    private fun drawDrivingRoute(
        mode: String,
        origin: LatLng,
        destination: LatLng,
        originTitle: String,
        destinationTitle: String,
        originHue: Float,
        destinationHue: Float,
        successText: String
    ) {
        val map = googleMap ?: return
        routeMode = mode
        riderLiveMarker = null
        driverLiveMarker = null
        map.clear()
        val originMarker = map.addMarker(
            MarkerOptions()
                .position(origin)
                .title(originTitle)
                .icon(BitmapDescriptorFactory.defaultMarker(originHue))
        )
        val destinationMarker = map.addMarker(
            MarkerOptions()
                .position(destination)
                .title(destinationTitle)
                .icon(BitmapDescriptorFactory.defaultMarker(destinationHue))
        )
        if (originTitle == getString(R.string.driver_current_location)) {
            driverLiveMarker = originMarker
        }
        if (originTitle == getString(R.string.pickup_marker)) {
            riderLiveMarker = originMarker
        }
        if (destinationTitle == getString(R.string.pickup_marker)) {
            riderLiveMarker = destinationMarker
        }
        moveCameraToRide(origin, destination)
        setRouteStatus(getString(R.string.route_loading))

        Thread {
            val routeResult = routesRepository.fetchRoute(origin, destination)
            activity?.runOnUiThread {
                val currentMap = googleMap ?: return@runOnUiThread
                if (routeMode != mode) return@runOnUiThread
                routeResult
                    .onSuccess { routePoints ->
                        if (routePoints.isNotEmpty()) {
                            currentMap.addPolyline(
                                PolylineOptions()
                                    .addAll(routePoints)
                                    .width(10f)
                                    .color(Color.BLACK)
                            )
                            setRouteStatus(successText)
                        } else {
                            showRouteUnavailable()
                        }
                    }
                    .onFailure {
                        showRouteUnavailable()
                    }
            }
        }.start()
    }

    private fun showRouteUnavailable() {
        setRouteStatus(getString(R.string.route_unavailable))
    }

    private fun startTripLocationUpdates() {
        if (!hasAcceptedRide()) return

        locationUpdateRunnable = object : Runnable {
            override fun run() {
                showDriverLocation()
                locationUpdatesHandler.postDelayed(this, 10000)
            }
        }.also { locationUpdatesHandler.postDelayed(it, 10000) }
    }

    private fun publishDriverLocation(driverLocation: LatLng) {
        realtimeClient?.sendDriverLocation(driverLocation.latitude, driverLocation.longitude)
    }

    private fun updateDriverLiveMarker(location: LatLng) {
        val marker = driverLiveMarker
        if (marker == null) {
            driverLiveMarker = googleMap?.addMarker(
                MarkerOptions()
                    .position(location)
                    .title(getString(R.string.driver_current_location))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            )
        } else {
            marker.position = location
        }
    }

    private fun updateRiderLiveMarker(ride: DriverRide) {
        val latitude = ride.riderCurrentLatitude ?: return
        val longitude = ride.riderCurrentLongitude ?: return
        val location = LatLng(latitude, longitude)
        updateRiderLiveMarker(location)
    }

    private fun updateRiderLiveMarker(location: LatLng) {
        val marker = riderLiveMarker
        if (marker == null) {
            riderLiveMarker = googleMap?.addMarker(
                MarkerOptions()
                    .position(location)
                    .title(getString(R.string.other_party_location))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE))
            )
        } else {
            marker.position = location
        }
    }

    private fun updateRiderLiveMarkerFromArgs() {
        val args = arguments ?: return
        if (!args.containsKey(ARG_RIDER_CURRENT_LATITUDE) || !args.containsKey(ARG_RIDER_CURRENT_LONGITUDE)) return
        updateRiderLiveMarker(
            LatLng(
                args.getDouble(ARG_RIDER_CURRENT_LATITUDE),
                args.getDouble(ARG_RIDER_CURRENT_LONGITUDE)
            )
        )
    }

    private fun updateDriverLiveMarkerFromArgs() {
        val args = arguments ?: return
        if (!args.containsKey(ARG_DRIVER_CURRENT_LATITUDE) || !args.containsKey(ARG_DRIVER_CURRENT_LONGITUDE)) return
        updateDriverLiveMarker(
            LatLng(
                args.getDouble(ARG_DRIVER_CURRENT_LATITUDE),
                args.getDouble(ARG_DRIVER_CURRENT_LONGITUDE)
            )
        )
    }

    private fun moveCameraToRide(pickup: LatLng, destination: LatLng) {
        val bounds = LatLngBounds.Builder()
            .include(pickup)
            .include(destination)
            .build()
        try {
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 120))
        } catch (_: IllegalStateException) {
            googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(pickup, 13f))
        }
    }

    private fun setRouteStatus(text: String) {
        view?.findViewById<TextView>(R.id.routeStatusText)?.text = text
    }

    private fun setEta(ride: DriverRide) {
        setEta(ride.status, ride.etaSeconds)
    }

    private fun setEta(status: String, seconds: Int?) {
        val etaText = view?.findViewById<TextView>(R.id.driverTripEtaText) ?: return
        if (seconds == null) {
            etaText.visibility = View.GONE
            etaText.text = ""
        } else {
            etaText.visibility = View.VISIBLE
            etaText.text = if (status == "Accepted") {
                getString(R.string.pickup_eta, RideTextFormatter.eta(seconds))
            } else {
                getString(R.string.destination_eta, RideTextFormatter.eta(seconds))
            }
        }
    }

    private fun connectLiveRideUpdates() {
        val id = rideId() ?: return
        realtimeClient?.disconnect()
        realtimeClient = RideRealtimeClient(
            rideId = id,
            onRideUpdated = { response ->
                activity?.runOnUiThread {
                    val ride = response.toDriverRideModel()
                    if (ride.id != id) return@runOnUiThread
                    handleLiveRideUpdate(ride)
                }
            },
            onError = { message ->
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
            }
        ).also { it.connect() }
    }

    private fun handleLiveRideUpdate(ride: DriverRide) {
        ActiveTripSession.activeRide = ride
        rideStatus = ride.status
        setEta(ride)
        updateRiderLiveMarker(ride)
        updateActionButtons()

        if (ride.status == "Cancelled" || ride.status == "Completed") {
            ActiveTripSession.activeRide = null
            returnToDashboard()
            return
        }

        if (ride.status == "InProgress" && routeMode != "to_destination") {
            showDestinationRoute()
        }
    }

    private fun bindRiderCall(view: View) {
        val phone = PhoneDialer.formatLebaneseNumber(riderPhoneNumber())
        val callButton = view.findViewById<TextView>(R.id.callRiderButton)
        callButton.visibility = if (phone == null) View.GONE else View.VISIBLE
        callButton.text = phone?.let { getString(R.string.call_rider, it) }.orEmpty()
        callButton.setOnClickListener {
            PhoneDialer.open(requireContext(), phone)
        }
    }

    private fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun pickupLocation(): LatLng? {
        val args = arguments ?: return null
        return LatLng(args.getDouble(ARG_PICKUP_LATITUDE), args.getDouble(ARG_PICKUP_LONGITUDE))
    }

    private fun destinationLocation(): LatLng? {
        val args = arguments ?: return null
        return LatLng(args.getDouble(ARG_DESTINATION_LATITUDE), args.getDouble(ARG_DESTINATION_LONGITUDE))
    }

    private fun rideId(): String? {
        return arguments?.getString(ARG_RIDE_ID)
    }

    private fun riderPhoneNumber(): String? {
        return arguments?.getString(ARG_RIDER_PHONE_NUMBER)
    }

    private fun rideStatus(): String {
        return arguments?.getString(ARG_STATUS) ?: "Accepted"
    }

    private fun initialEtaSeconds(): Int? {
        val args = arguments ?: return null
        return if (args.containsKey(ARG_ETA_SECONDS)) args.getInt(ARG_ETA_SECONDS) else null
    }

    private fun hasAcceptedRide(): Boolean {
        return arguments?.containsKey(ARG_PICKUP_LATITUDE) == true
    }

    private fun updateActionButtons() {
        val pickedUpButton = view?.findViewById<Button>(R.id.pickedUpRiderButton)
        val paidButton = view?.findViewById<Button>(R.id.markPaidButton)
        val isHeadingToRider = rideStatus == "Accepted"
        pickedUpButton?.visibility = if (isHeadingToRider) View.VISIBLE else View.GONE
        pickedUpButton?.isEnabled = isHeadingToRider
        paidButton?.visibility = if (rideStatus == "InProgress") View.VISIBLE else View.GONE
        paidButton?.isEnabled = rideStatus == "InProgress"
    }

    companion object {
        private const val ARG_RIDE_ID = "rideId"
        private const val ARG_RIDER_PHONE_NUMBER = "riderPhoneNumber"
        private const val ARG_STATUS = "status"
        private const val ARG_ETA_SECONDS = "etaSeconds"
        private const val ARG_PICKUP_LATITUDE = "pickupLatitude"
        private const val ARG_PICKUP_LONGITUDE = "pickupLongitude"
        private const val ARG_DESTINATION_LATITUDE = "destinationLatitude"
        private const val ARG_DESTINATION_LONGITUDE = "destinationLongitude"
        private const val ARG_RIDER_CURRENT_LATITUDE = "riderCurrentLatitude"
        private const val ARG_RIDER_CURRENT_LONGITUDE = "riderCurrentLongitude"
        private const val ARG_DRIVER_CURRENT_LATITUDE = "driverCurrentLatitude"
        private const val ARG_DRIVER_CURRENT_LONGITUDE = "driverCurrentLongitude"

        fun newInstance(ride: DriverRide): DriverTripFragment {
            return DriverTripFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_RIDE_ID, ride.id)
                    putString(ARG_RIDER_PHONE_NUMBER, ride.riderPhoneNumber)
                    putString(ARG_STATUS, ride.status)
                    ride.etaSeconds?.let { putInt(ARG_ETA_SECONDS, it) }
                    putDouble(ARG_PICKUP_LATITUDE, ride.pickupLatitude)
                    putDouble(ARG_PICKUP_LONGITUDE, ride.pickupLongitude)
                    putDouble(ARG_DESTINATION_LATITUDE, ride.destinationLatitude)
                    putDouble(ARG_DESTINATION_LONGITUDE, ride.destinationLongitude)
                    ride.riderCurrentLatitude?.let { putDouble(ARG_RIDER_CURRENT_LATITUDE, it) }
                    ride.riderCurrentLongitude?.let { putDouble(ARG_RIDER_CURRENT_LONGITUDE, it) }
                    ride.driverCurrentLatitude?.let { putDouble(ARG_DRIVER_CURRENT_LATITUDE, it) }
                    ride.driverCurrentLongitude?.let { putDouble(ARG_DRIVER_CURRENT_LONGITUDE, it) }
                }
            }
        }
    }
}
