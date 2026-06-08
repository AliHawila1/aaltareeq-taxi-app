package com.aaltareeq.mobile.rider.home

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Geocoder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.rider.CreateRideRequest
import com.aaltareeq.mobile.rider.RiderRide
import com.aaltareeq.mobile.rider.RiderShellFragment
import com.aaltareeq.mobile.rider.RiderViewModel
import com.aaltareeq.mobile.rider.trip.RiderTripFragment
import com.aaltareeq.mobile.shared.data.RoutesRepository
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import java.util.Locale

class RiderHomeFragment : Fragment(R.layout.fragment_rider_home) {
    private val viewModel: RiderViewModel by viewModels()
    private val routesRepository = RoutesRepository()
    private var googleMap: GoogleMap? = null
    private var currentLocation: LatLng? = null
    private val defaultMapLocation = LatLng(33.8938, 35.5018)
    private val ridePollHandler = Handler(Looper.getMainLooper())
    private var ridePollRunnable: Runnable? = null
    private var activeRide: RiderRide? = null
    private var driverLiveMarker: Marker? = null
    private var ratingDialogShowing = false
    private var openingTrip = false
    private val promptedRatingRideIds = mutableSetOf<String>()
    private var cancelButton: Button? = null
    private var confirmRideButton: Button? = null
    private var statusText: TextView? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showRiderLocation()
        } else {
            currentLocation = defaultMapLocation
            googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultMapLocation, 16f))
            Toast.makeText(requireContext(), R.string.location_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val mapFragment = childFragmentManager.findFragmentById(R.id.riderMap) as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also { fragment ->
                childFragmentManager.commit {
                    setReorderingAllowed(true)
                    replace(R.id.riderMap, fragment)
                }
            }

        mapFragment.getMapAsync { map ->
            googleMap = map
            configureMap(map)
            requestLocationIfNeeded()
            viewModel.loadActiveRide()
            viewModel.loadPendingRatingRide()
            startRidePolling()
        }

        confirmRideButton = view.findViewById(R.id.confirmRideButton)
        cancelButton = view.findViewById(R.id.cancelRideButton)
        statusText = view.findViewById(R.id.riderRideStatusText)

        confirmRideButton?.setOnClickListener {
            confirmRide(view)
        }

        cancelButton?.setOnClickListener {
            val ride = activeRide
            if (ride == null) {
                Toast.makeText(requireContext(), R.string.route_unavailable, Toast.LENGTH_SHORT).show()
            } else {
                cancelButton?.isEnabled = false
                viewModel.cancelRide(ride.id)
            }
        }

        viewModel.message.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }

        viewModel.activeRide.observe(viewLifecycleOwner) { ride ->
            activeRide = ride
            showOpenRideState(ride)
            if (ride?.status == "Accepted" || ride?.status == "InProgress") {
                openTrip(ride)
                return@observe
            }

            if (ride?.status == "Completed" && ride.driverRating == null) {
                showRatingDialog(ride)
            }
        }

        viewModel.pendingRatingRide.observe(viewLifecycleOwner) { ride ->
            if (ride != null && ride.driverRating == null) {
                showRatingDialog(ride)
            }
        }

        viewModel.rideCancelled.observe(viewLifecycleOwner) {
            cancelButton?.isEnabled = true
            showOpenRideState(null)
        }
    }

    private fun showOpenRideState(ride: RiderRide?) {
        val isOpenOnHome = ride?.status == "Requested"
        statusText?.visibility = if (isOpenOnHome) View.VISIBLE else View.GONE
        cancelButton?.visibility = if (isOpenOnHome) View.VISIBLE else View.GONE
        confirmRideButton?.isEnabled = !isOpenOnHome
        statusText?.text = when (ride?.status) {
            "Requested" -> getString(R.string.waiting_for_driver)
            else -> ""
        }
        if (!isOpenOnHome) {
            cancelButton?.isEnabled = true
        }
    }

    override fun onDestroyView() {
        ridePollRunnable?.let(ridePollHandler::removeCallbacks)
        ridePollRunnable = null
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

    private fun requestLocationIfNeeded() {
        if (hasFineLocationPermission()) {
            showRiderLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    private fun showRiderLocation() {
        val map = googleMap ?: return
        if (!hasFineLocationPermission()) return

        map.isMyLocationEnabled = true

        val fusedLocationProvider = LocationServices.getFusedLocationProviderClient(requireActivity())
        fusedLocationProvider.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                val cameraLocation = location?.let { LatLng(it.latitude, it.longitude) } ?: defaultMapLocation
                currentLocation = cameraLocation
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(cameraLocation, 16f))
                activeRide?.let { ride ->
                    if (ride.status != "Completed" && ride.status != "Cancelled") {
                        viewModel.updateRiderLocation(ride.id, cameraLocation.latitude, cameraLocation.longitude)
                    }
                }

                if (location == null) {
                    Toast.makeText(requireContext(), R.string.location_unavailable, Toast.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener {
                currentLocation = defaultMapLocation
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultMapLocation, 12f))
                Toast.makeText(requireContext(), R.string.location_unavailable, Toast.LENGTH_LONG).show()
            }
    }

    private fun confirmRide(view: View) {
        val pickup = currentLocation ?: defaultMapLocation

        val pickupAddress = view.findViewById<EditText>(R.id.pickupInput).text.toString()
            .ifBlank { getString(R.string.current_location) }
        val destinationAddress = view.findViewById<EditText>(R.id.destinationInput).text.toString()

        if (destinationAddress.isBlank()) {
            Toast.makeText(requireContext(), R.string.destination_required, Toast.LENGTH_LONG).show()
            return
        }

        Thread {
            val destination = geocodeAddress(destinationAddress)
            activity?.runOnUiThread {
                if (destination == null) {
                    Toast.makeText(requireContext(), R.string.destination_not_found, Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }

                drawRidePreview(pickup, destination)
                viewModel.confirmRide(
                    CreateRideRequest(
                        pickupAddress = pickupAddress,
                        pickupLatitude = pickup.latitude,
                        pickupLongitude = pickup.longitude,
                        destinationAddress = destinationAddress,
                        destinationLatitude = destination.latitude,
                        destinationLongitude = destination.longitude
                    )
                )
            }
        }.start()
    }

    private fun drawRidePreview(pickup: LatLng, destination: LatLng) {
        val map = googleMap ?: return
        map.clear()
        map.addMarker(
            MarkerOptions()
                .position(pickup)
                .title(getString(R.string.pickup_marker))
        )
        map.addMarker(
            MarkerOptions()
                .position(destination)
                .title(getString(R.string.destination_marker))
        )
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(pickup, 13f))

        Thread {
            val routeResult = routesRepository.fetchRoute(pickup, destination)
            activity?.runOnUiThread {
                val currentMap = googleMap ?: return@runOnUiThread
                routeResult.onSuccess { points ->
                    if (points.isNotEmpty()) {
                        currentMap.addPolyline(
                            PolylineOptions()
                                .addAll(points)
                                .width(10f)
                                .color(Color.BLACK)
                        )
                    }
                }
            }
        }.start()
    }

    private fun geocodeAddress(address: String): LatLng? {
        return try {
            val results = Geocoder(requireContext(), Locale.getDefault()).getFromLocationName(address, 1)
            results?.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
        } catch (_: Exception) {
            null
        }
    }

    private fun startRidePolling() {
        ridePollRunnable = object : Runnable {
            override fun run() {
                viewModel.loadActiveRide()
                viewModel.loadPendingRatingRide()
                if (hasFineLocationPermission()) {
                    showRiderLocation()
                }
                ridePollHandler.postDelayed(this, 8000)
            }
        }.also { ridePollHandler.postDelayed(it, 8000) }
    }

    private fun updateDriverLiveMarker(ride: RiderRide?) {
        val latitude = ride?.driverCurrentLatitude ?: return
        val longitude = ride.driverCurrentLongitude ?: return
        val location = LatLng(latitude, longitude)
        val marker = driverLiveMarker
        if (marker == null) {
            driverLiveMarker = googleMap?.addMarker(
                MarkerOptions()
                    .position(location)
                    .title(getString(R.string.other_party_location))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            )
        } else {
            marker.position = location
        }
    }

    private fun showRatingDialog(ride: RiderRide) {
        if (ratingDialogShowing) return
        if (!promptedRatingRideIds.add(ride.id)) return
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
            }
            .setOnCancelListener {
                ratingDialogShowing = false
            }
            .show()
    }

    private fun openTrip(ride: RiderRide) {
        if (openingTrip) return
        openingTrip = true
        ridePollRunnable?.let(ridePollHandler::removeCallbacks)
        ridePollRunnable = null
        (parentFragment as? RiderShellFragment)?.openTrip(ride) ?: parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, RiderTripFragment.newInstance(ride))
        }
    }

    private fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}
