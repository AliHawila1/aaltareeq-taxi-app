package com.aaltareeq.mobile.driver

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class DriverViewModel(
    private val repository: DriverRepository = DriverRepository()
) : ViewModel() {
    private val _message = MutableLiveData<String>()
    val message: LiveData<String> = _message

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private val _statusError = MutableLiveData<String>()
    val statusError: LiveData<String> = _statusError

    private val _onlineStatus = MutableLiveData<Boolean>()
    val onlineStatus: LiveData<Boolean> = _onlineStatus

    private val _statusUpdating = MutableLiveData<Boolean>()
    val statusUpdating: LiveData<Boolean> = _statusUpdating

    private val _rideRequests = MutableLiveData<List<DriverRide>>()
    val rideRequests: LiveData<List<DriverRide>> = _rideRequests

    private val _acceptedRide = MutableLiveData<DriverRide>()
    val acceptedRide: LiveData<DriverRide> = _acceptedRide

    private val _profile = MutableLiveData<DriverProfile>()
    val profile: LiveData<DriverProfile> = _profile

    private val _tripRide = MutableLiveData<DriverRide>()
    val tripRide: LiveData<DriverRide> = _tripRide

    private val _activeRide = MutableLiveData<DriverRide?>()
    val activeRide: LiveData<DriverRide?> = _activeRide

    private val _rideHistory = MutableLiveData<List<DriverRide>>()
    val rideHistory: LiveData<List<DriverRide>> = _rideHistory

    fun loadProfile() {
        repository.getProfile(
            onSuccess = { profile ->
                _profile.postValue(profile)
                _onlineStatus.postValue(profile.availabilityStatus == DriverStatus.Online.name)
            },
            onError = { _error.postValue(it) }
        )
    }

    fun setOnline(online: Boolean, latitude: Double?, longitude: Double?) {
        val status = if (online) DriverStatus.Online else DriverStatus.Offline
        _statusUpdating.postValue(true)
        repository.setStatus(
            status = status,
            latitude = if (online) latitude else null,
            longitude = if (online) longitude else null,
            onSuccess = {
                _statusUpdating.postValue(false)
                _onlineStatus.postValue(online)
                _message.postValue(if (online) "You are online." else "You are offline.")
                if (online) {
                    loadRideRequests()
                } else {
                    _rideRequests.postValue(emptyList())
                }
            },
            onError = {
                _statusUpdating.postValue(false)
                _onlineStatus.postValue(!online)
                _statusError.postValue(it)
            }
        )
    }

    fun loadRideRequests() {
        repository.getRideRequests(
            onSuccess = { _rideRequests.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun loadRideHistory() {
        repository.getRideHistory(
            onSuccess = { _rideHistory.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun loadActiveRide() {
        repository.getActiveRide(
            onSuccess = { _activeRide.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun acceptRide(ride: DriverRide) {
        repository.acceptRide(
            rideId = ride.id,
            onSuccess = {
                _message.postValue("Ride accepted.")
                _acceptedRide.postValue(it)
            },
            onError = { _error.postValue(it) }
        )
    }

    fun updateDriverLocation(rideId: String, latitude: Double, longitude: Double) {
        repository.updateDriverLocation(
            rideId = rideId,
            latitude = latitude,
            longitude = longitude,
            onSuccess = { _tripRide.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }
}
