package com.aaltareeq.mobile.rider.trip

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.rider.RiderRide
import com.aaltareeq.mobile.rider.RiderShellFragment
import com.aaltareeq.mobile.rider.RiderViewModel
import com.aaltareeq.mobile.rider.home.RiderHomeFragment
import com.aaltareeq.mobile.rider.toRiderRideModel
import com.aaltareeq.mobile.shared.data.RideRealtimeClient
import com.aaltareeq.mobile.shared.data.RoutesRepository
import com.aaltareeq.mobile.shared.ui.MoneyFormatter
import com.aaltareeq.mobile.shared.ui.PhoneDialer
import com.aaltareeq.mobile.shared.ui.RideTextFormatter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions

class RiderTripFragment : Fragment(R.layout.fragment_rider_trip) {
    private val viewModel: RiderViewModel by viewModels()
    private val routesRepository = RoutesRepository()
    private val updatesHandler = Handler(Looper.getMainLooper())
    private var updatesRunnable: Runnable? = null
    private var googleMap: GoogleMap? = null
    private var riderMarker: Marker? = null
    private var driverMarker: Marker? = null
    private var ratingDialogShowing = false
    private var routeDrawn = false
    private var realtimeClient: RideRealtimeClient? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            publishRiderLocation()
        } else {
            Toast.makeText(requireContext(), R.string.location_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<Button>(R.id.cancelRiderTripButton).setOnClickListener { button ->
            button.isEnabled = false
            viewModel.cancelRide(rideId())
        }
        bindDriverCall(view)
        setFare(initialFareAmount())
        setEta(initialStatus(), initialEtaSeconds())
        connectLiveRideUpdates()

        val mapFragment = childFragmentManager.findFragmentById(R.id.riderTripMap) as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also { fragment ->
                childFragmentManager.commit {
                    setReorderingAllowed(true)
                    replace(R.id.riderTripMap, fragment)
                }
            }

        mapFragment.getMapAsync { map ->
            googleMap = map
            configureMap(map)
            viewModel.loadActiveRide()
            startUpdates()
        }

        viewModel.activeRide.observe(viewLifecycleOwner) { ride ->
            if (ride == null) {
                viewModel.loadPendingRatingRide()
                returnToHome()
                return@observe
            }

            if (ride.id != rideId()) {
                returnToHome()
                return@observe
            }

            setFare(ride.fareAmount)
            setEta(ride)

            renderRide(ride)
        }

        viewModel.pendingRatingRide.observe(viewLifecycleOwner) { ride ->
            if (ride != null && ride.driverRating == null) {
                showRatingDialog(ride)
            }
        }

        viewModel.message.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }

        viewModel.rideCancelled.observe(viewLifecycleOwner) {
            Toast.makeText(requireContext(), R.string.ride_cancelled, Toast.LENGTH_SHORT).show()
            returnToHome()
        }
    }

    override fun onDestroyView() {
        updatesRunnable?.let(updatesHandler::removeCallbacks)
        updatesRunnable = null
        realtimeClient?.disconnect()
        realtimeClient = null
        super.onDestroyView()
    }

    @SuppressLint("MissingPermission")
    private fun configureMap(map: GoogleMap) {
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = true
        if (hasFineLocationPermission()) {
            map.isMyLocationEnabled = true
        }
    }

    private fun showRoute() {
        if (routeDrawn) return
        val map = googleMap ?: return
        val pickup = pickupLocation()
        val destination = destinationLocation()
        routeDrawn = true

        map.addMarker(
            MarkerOptions()
                .position(pickup)
                .title(getString(R.string.pickup_marker))
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )
        map.addMarker(
            MarkerOptions()
                .position(destination)
                .title(getString(R.string.destination_marker))
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )
        moveCameraToRide(pickup, destination)

        Thread {
            val routeResult = routesRepository.fetchRoute(pickup, destination)
            activity?.runOnUiThread {
                val currentMap = googleMap ?: return@runOnUiThread
                routeResult
                    .onSuccess { points ->
                        if (points.isNotEmpty()) {
                            currentMap.addPolyline(
                                PolylineOptions()
                                    .addAll(points)
                                    .width(10f)
                                    .color(Color.BLACK)
                            )
                            setStatus(getString(R.string.route_ready))
                        } else {
                            setStatus(getString(R.string.route_unavailable))
                        }
                    }
                    .onFailure {
                        setStatus(getString(R.string.route_unavailable))
                    }
            }
        }.start()
    }

    private fun startUpdates() {
        if (!hasFineLocationPermission()) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        updatesRunnable = object : Runnable {
            override fun run() {
                publishRiderLocation()
                updatesHandler.postDelayed(this, 10000)
            }
        }.also { updatesHandler.post(it) }
    }

    private fun renderRide(ride: RiderRide) {
        if (ride.status == "Completed" && ride.driverRating == null) {
            showRatingDialog(ride)
        } else if (ride.status == "Completed") {
            returnToHome()
        } else if (ride.status == "Accepted" || ride.status == "InProgress") {
            showRoute()
            updateStatus(ride)
            updateDriverMarker(ride)
            updateRiderMarker(ride)
        } else {
            returnToHome()
        }
    }

    @SuppressLint("MissingPermission")
    private fun publishRiderLocation() {
        val rideId = rideId()
        if (!hasFineLocationPermission()) return

        val locationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location == null) return@addOnSuccessListener
                val point = LatLng(location.latitude, location.longitude)
                updateLocalRiderMarker(point)
                viewModel.updateRiderLocation(rideId, point.latitude, point.longitude)
            }
    }

    private fun updateStatus(ride: RiderRide) {
        when (ride.status) {
            "Accepted" -> setStatus(getString(R.string.driver_on_the_way))
            "InProgress" -> setStatus(getString(R.string.trip_in_progress))
            "Completed" -> setStatus(getString(R.string.trip_completed))
            else -> setStatus(getString(R.string.route_loading))
        }
    }

    private fun updateDriverMarker(ride: RiderRide) {
        val latitude = ride.driverCurrentLatitude ?: return
        val longitude = ride.driverCurrentLongitude ?: return
        val point = LatLng(latitude, longitude)
        val marker = driverMarker
        if (marker == null) {
            driverMarker = googleMap?.addMarker(
                MarkerOptions()
                    .position(point)
                    .title(getString(R.string.driver_current_location))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            )
        } else {
            marker.position = point
        }
    }

    private fun updateRiderMarker(ride: RiderRide) {
        val latitude = ride.riderCurrentLatitude ?: return
        val longitude = ride.riderCurrentLongitude ?: return
        updateLocalRiderMarker(LatLng(latitude, longitude))
    }

    private fun updateLocalRiderMarker(point: LatLng) {
        val marker = riderMarker
        if (marker == null) {
            riderMarker = googleMap?.addMarker(
                MarkerOptions()
                    .position(point)
                    .title(getString(R.string.current_location))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE))
            )
        } else {
            marker.position = point
        }
    }

    private fun showRatingDialog(ride: RiderRide) {
        if (ratingDialogShowing) return
        ratingDialogShowing = true
        val values = arrayOf("1", "2", "3", "4", "5")
        var selectedRating = 5
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.rate_driver_title))
            .setSingleChoiceItems(values, 4) { _, which ->
                selectedRating = which + 1
            }
            .setPositiveButton(R.string.submit_rating) { _, _ ->
                ratingDialogShowing = false
                viewModel.rateDriver(ride.id, selectedRating)
                returnToHome()
            }
            .setOnCancelListener {
                ratingDialogShowing = false
            }
            .show()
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

    private fun returnToHome() {
        updatesRunnable?.let(updatesHandler::removeCallbacks)
        updatesRunnable = null
        realtimeClient?.disconnect()
        realtimeClient = null
        (parentFragment as? RiderShellFragment)?.showHome() ?: parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, RiderHomeFragment())
        }
    }

    private fun setStatus(text: String) {
        view?.findViewById<TextView>(R.id.riderTripStatusText)?.text = text
    }

    private fun setFare(amount: Double?) {
        val fareText = view?.findViewById<TextView>(R.id.riderTripFareText) ?: return
        if (amount == null) {
            fareText.visibility = View.GONE
            fareText.text = ""
        } else {
            fareText.visibility = View.VISIBLE
            fareText.text = getString(R.string.trip_price, MoneyFormatter.lbp(amount))
        }
    }

    private fun setEta(ride: RiderRide) {
        setEta(ride.status, ride.etaSeconds)
    }

    private fun setEta(status: String, seconds: Int?) {
        val etaText = view?.findViewById<TextView>(R.id.riderTripEtaText) ?: return
        if (seconds == null) {
            etaText.visibility = View.GONE
            etaText.text = ""
        } else {
            etaText.visibility = View.VISIBLE
            etaText.text = if (status == "Accepted") {
                getString(R.string.driver_arriving_eta, RideTextFormatter.eta(seconds))
            } else {
                getString(R.string.trip_arriving_eta, RideTextFormatter.eta(seconds))
            }
        }
    }

    private fun connectLiveRideUpdates() {
        realtimeClient?.disconnect()
        realtimeClient = RideRealtimeClient(
            rideId = rideId(),
            onRideUpdated = { response ->
                activity?.runOnUiThread {
                    val ride = response.toRiderRideModel()
                    if (ride.id != rideId()) return@runOnUiThread
                    setFare(ride.fareAmount)
                    setEta(ride)
                    renderRide(ride)
                }
            },
            onError = { message ->
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
            }
        ).also { it.connect() }
    }

    private fun bindDriverCall(view: View) {
        val phone = PhoneDialer.formatLebaneseNumber(driverPhoneNumber())
        val callButton = view.findViewById<TextView>(R.id.callDriverButton)
        callButton.visibility = if (phone == null) View.GONE else View.VISIBLE
        callButton.text = phone?.let { getString(R.string.call_driver, it) }.orEmpty()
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

    private fun rideId(): String = requireArguments().getString(ARG_RIDE_ID) ?: error("Missing ride id.")
    private fun driverPhoneNumber(): String = requireArguments().getString(ARG_DRIVER_PHONE_NUMBER).orEmpty()
    private fun initialFareAmount(): Double? {
        val args = arguments ?: return null
        return if (args.containsKey(ARG_FARE_AMOUNT)) args.getDouble(ARG_FARE_AMOUNT) else null
    }
    private fun initialEtaSeconds(): Int? {
        val args = arguments ?: return null
        return if (args.containsKey(ARG_ETA_SECONDS)) args.getInt(ARG_ETA_SECONDS) else null
    }
    private fun initialStatus(): String = requireArguments().getString(ARG_STATUS).orEmpty()
    private fun pickupLocation(): LatLng = LatLng(
        requireArguments().getDouble(ARG_PICKUP_LATITUDE),
        requireArguments().getDouble(ARG_PICKUP_LONGITUDE)
    )
    private fun destinationLocation(): LatLng = LatLng(
        requireArguments().getDouble(ARG_DESTINATION_LATITUDE),
        requireArguments().getDouble(ARG_DESTINATION_LONGITUDE)
    )

    companion object {
        private const val ARG_RIDE_ID = "rideId"
        private const val ARG_DRIVER_PHONE_NUMBER = "driverPhoneNumber"
        private const val ARG_FARE_AMOUNT = "fareAmount"
        private const val ARG_ETA_SECONDS = "etaSeconds"
        private const val ARG_STATUS = "status"
        private const val ARG_PICKUP_LATITUDE = "pickupLatitude"
        private const val ARG_PICKUP_LONGITUDE = "pickupLongitude"
        private const val ARG_DESTINATION_LATITUDE = "destinationLatitude"
        private const val ARG_DESTINATION_LONGITUDE = "destinationLongitude"

        fun newInstance(ride: RiderRide): RiderTripFragment {
            return RiderTripFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_RIDE_ID, ride.id)
                    putString(ARG_DRIVER_PHONE_NUMBER, ride.driverPhoneNumber)
                    ride.fareAmount?.let { putDouble(ARG_FARE_AMOUNT, it) }
                    ride.etaSeconds?.let { putInt(ARG_ETA_SECONDS, it) }
                    putString(ARG_STATUS, ride.status)
                    putDouble(ARG_PICKUP_LATITUDE, ride.pickupLatitude)
                    putDouble(ARG_PICKUP_LONGITUDE, ride.pickupLongitude)
                    putDouble(ARG_DESTINATION_LATITUDE, ride.destinationLatitude)
                    putDouble(ARG_DESTINATION_LONGITUDE, ride.destinationLongitude)
                }
            }
        }
    }
}
