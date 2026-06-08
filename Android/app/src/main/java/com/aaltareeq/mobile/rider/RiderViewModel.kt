package com.aaltareeq.mobile.rider

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class RiderViewModel(
    private val repository: RideRepository = RideRepository()
) : ViewModel() {
    private val _message = MutableLiveData<String>()
    val message: LiveData<String> = _message

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private val _activeRide = MutableLiveData<RiderRide?>()
    val activeRide: LiveData<RiderRide?> = _activeRide

    private val _pendingRatingRide = MutableLiveData<RiderRide?>()
    val pendingRatingRide: LiveData<RiderRide?> = _pendingRatingRide

    private val _rideHistory = MutableLiveData<List<RiderRide>>()
    val rideHistory: LiveData<List<RiderRide>> = _rideHistory

    private val _rideCancelled = MutableLiveData<Boolean>()
    val rideCancelled: LiveData<Boolean> = _rideCancelled

    fun confirmRide(request: CreateRideRequest) {
        repository.createRide(
            request = request,
            onSuccess = {
                _activeRide.postValue(it)
                _message.postValue("Ride requested successfully.")
            },
            onError = { _error.postValue(it) }
        )
    }

    fun loadActiveRide() {
        repository.getActiveRide(
            onSuccess = { _activeRide.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun loadPendingRatingRide() {
        repository.getPendingRatingRide(
            onSuccess = { _pendingRatingRide.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun loadRideHistory() {
        repository.getRideHistory(
            onSuccess = { _rideHistory.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun updateRiderLocation(rideId: String, latitude: Double, longitude: Double) {
        repository.updateRiderLocation(
            rideId = rideId,
            latitude = latitude,
            longitude = longitude,
            onSuccess = { _activeRide.postValue(it) },
            onError = { _error.postValue(it) }
        )
    }

    fun cancelRide(rideId: String) {
        repository.cancelRide(
            rideId = rideId,
            onSuccess = {
                _message.postValue("Ride cancelled.")
                _activeRide.postValue(null)
                _rideCancelled.postValue(true)
            },
            onError = { _error.postValue(it) }
        )
    }

    fun rateDriver(rideId: String, rating: Int) {
        repository.rateDriver(
            rideId = rideId,
            rating = rating,
            onSuccess = {
                _message.postValue("Thanks, your rating was saved.")
                _pendingRatingRide.postValue(null)
                _activeRide.postValue(null)
            },
            onError = { _error.postValue(it) }
        )
    }
}
