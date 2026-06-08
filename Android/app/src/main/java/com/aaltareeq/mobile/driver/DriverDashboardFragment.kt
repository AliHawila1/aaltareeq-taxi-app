package com.aaltareeq.mobile.driver

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.auth.LoginFragment
import com.aaltareeq.mobile.driver.history.DriverHistoryFragment
import com.aaltareeq.mobile.shared.data.ProfileImageStore
import com.aaltareeq.mobile.shared.data.SessionStore
import com.aaltareeq.mobile.shared.ui.MoneyFormatter
import com.aaltareeq.mobile.shared.ui.PhoneDialer
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

class DriverDashboardFragment : Fragment(R.layout.fragment_driver_dashboard) {
    private val viewModel: DriverViewModel by viewModels()
    private var onlineSwitch: SwitchCompat? = null
    private var currentRide: DriverRide? = null
    private val defaultDriverLocation = Pair(33.8938, 35.5018)
    private var profileImage: ImageView? = null
    private var ignoreOnlineSwitchChanges = false

    private val profileImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val session = SessionStore.currentSession ?: return@registerForActivityResult
        if (uri != null) {
            val savedUri = ProfileImageStore.save(requireContext(), session.userId, uri)
            profileImage?.setImageURI(savedUri)
            profileImage?.setPadding(0, 0, 0, 0)
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            updateOnlineStatus(true)
        } else {
            setOnlineSwitchChecked(false)
            onlineSwitch?.isEnabled = true
            Toast.makeText(requireContext(), R.string.location_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindProfile(view)
        viewModel.loadProfile()
        viewModel.loadActiveRide()

        onlineSwitch = view.findViewById(R.id.onlineSwitch)
        val rideRequestSummary = view.findViewById<TextView>(R.id.rideRequestSummary)
        val acceptRideButton = view.findViewById<Button>(R.id.startTripButton)
        val refreshRideButton = view.findViewById<Button>(R.id.endTripButton)
        val backToTripButton = view.findViewById<Button>(R.id.backToTripButton)
        val viewHistoryButton = view.findViewById<Button>(R.id.viewDriverHistoryButton)
        val callRiderButton = view.findViewById<TextView>(R.id.callRiderButton)

        acceptRideButton.isEnabled = false
        backToTripButton.isEnabled = ActiveTripSession.activeRide != null

        onlineSwitch?.setOnCheckedChangeListener { _, checked ->
            if (ignoreOnlineSwitchChanges) {
                return@setOnCheckedChangeListener
            }

            if (checked && !hasFineLocationPermission()) {
                onlineSwitch?.isEnabled = false
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            } else {
                updateOnlineStatus(checked)
            }
        }

        acceptRideButton.setOnClickListener {
            val ride = currentRide
            if (ride == null) {
                Toast.makeText(requireContext(), R.string.no_ride_requests, Toast.LENGTH_SHORT).show()
            } else {
                viewModel.acceptRide(ride)
            }
        }

        refreshRideButton.setOnClickListener {
            viewModel.loadRideRequests()
        }

        backToTripButton.setOnClickListener {
            val activeRide = ActiveTripSession.activeRide
            if (activeRide == null) {
                Toast.makeText(requireContext(), R.string.no_ride_requests, Toast.LENGTH_SHORT).show()
            } else {
                openTrip(activeRide)
            }
        }

        viewHistoryButton.setOnClickListener {
            parentFragmentManager.commit {
                setReorderingAllowed(true)
                replace(R.id.fragmentContainer, DriverHistoryFragment())
            }
        }

        view.findViewById<Button>(R.id.logoutButton).setOnClickListener {
            logout()
        }

        callRiderButton.setOnClickListener {
            PhoneDialer.open(requireContext(), currentRide?.riderPhoneNumber)
        }

        viewModel.rideRequests.observe(viewLifecycleOwner) { rides ->
            currentRide = rides.firstOrNull()
            acceptRideButton.isEnabled = currentRide != null
            rideRequestSummary.text = currentRide?.let { ride ->
                val riderPhone = PhoneDialer.formatLebaneseNumber(ride.riderPhoneNumber) ?: "-"
                "Rider: ${ride.riderName.ifBlank { "-" }}\nPhone: $riderPhone\n\nPickup: ${ride.pickupAddress}\nDestination: ${ride.destinationAddress}\nFare: ${MoneyFormatter.lbp(ride.fareAmount)}"
            } ?: getString(R.string.no_ride_requests)
            val riderPhone = PhoneDialer.formatLebaneseNumber(currentRide?.riderPhoneNumber)
            callRiderButton.visibility = if (riderPhone == null) View.GONE else View.VISIBLE
            callRiderButton.text = riderPhone?.let { getString(R.string.call_rider, it) }.orEmpty()
        }

        viewModel.acceptedRide.observe(viewLifecycleOwner) { ride ->
            ActiveTripSession.activeRide = ride
            openTrip(ride)
        }

        viewModel.activeRide.observe(viewLifecycleOwner) { ride ->
            val tripRide = ride?.takeIf { it.status == "Accepted" || it.status == "InProgress" }
            ActiveTripSession.activeRide = tripRide
            backToTripButton.isEnabled = tripRide != null
        }

        viewModel.profile.observe(viewLifecycleOwner) { profile ->
            val ratingText = profile.averageRating?.let {
                getString(R.string.driver_rating, it, profile.ratingCount)
            } ?: getString(R.string.rating_not_available)
            view.findViewById<TextView>(R.id.profileRating).text = ratingText
        }

        viewModel.message.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }

        viewModel.onlineStatus.observe(viewLifecycleOwner) { online ->
            setOnlineSwitchChecked(online)
        }

        viewModel.statusUpdating.observe(viewLifecycleOwner) { updating ->
            onlineSwitch?.isEnabled = !updating
        }

        viewModel.statusError.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }
    }

    private fun bindProfile(view: View) {
        val session = SessionStore.currentSession ?: return
        profileImage = view.findViewById(R.id.profileImage)
        view.findViewById<TextView>(R.id.profileName).text = session.fullName
        view.findViewById<TextView>(R.id.profilePhone).text =
            session.phoneNumber?.ifBlank { null } ?: getString(R.string.phone_number_unavailable)

        ProfileImageStore.imageUri(requireContext(), session.userId)?.let { uri ->
            profileImage?.setImageURI(uri)
            profileImage?.setPadding(0, 0, 0, 0)
        }

        profileImage?.setOnClickListener {
            profileImageLauncher.launch("image/*")
        }
    }

    @SuppressLint("MissingPermission")
    private fun updateOnlineStatus(online: Boolean) {
        if (!online) {
            viewModel.setOnline(false, null, null)
            return
        }

        onlineSwitch?.isEnabled = false
        val locationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (!isAdded) {
                    return@addOnSuccessListener
                }

                if (location == null) {
                    viewModel.setOnline(
                        true,
                        defaultDriverLocation.first,
                        defaultDriverLocation.second
                    )
                    Toast.makeText(requireContext(), R.string.using_default_beirut_location, Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }

                viewModel.setOnline(true, location.latitude, location.longitude)
            }
            .addOnFailureListener {
                if (!isAdded) {
                    return@addOnFailureListener
                }

                setOnlineSwitchChecked(false)
                onlineSwitch?.isEnabled = true
                Toast.makeText(requireContext(), R.string.location_unavailable, Toast.LENGTH_LONG).show()
            }
    }

    private fun setOnlineSwitchChecked(checked: Boolean) {
        val switch = onlineSwitch ?: return
        if (switch.isChecked == checked) {
            return
        }

        ignoreOnlineSwitchChanges = true
        switch.isChecked = checked
        ignoreOnlineSwitchChanges = false
    }

    private fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun openTrip(ride: DriverRide) {
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, DriverTripFragment.newInstance(ride))
        }
    }

    private fun logout() {
        ActiveTripSession.activeRide = null
        SessionStore.currentSession = null
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, LoginFragment())
        }
    }
}
