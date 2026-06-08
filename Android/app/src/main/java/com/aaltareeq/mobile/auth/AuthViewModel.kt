package com.aaltareeq.mobile.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.aaltareeq.mobile.shared.data.AuthRepository
import com.aaltareeq.mobile.shared.data.SessionStore
import com.aaltareeq.mobile.notifications.DeviceTokenRepository
import com.google.firebase.messaging.FirebaseMessaging
import com.aaltareeq.mobile.shared.domain.RegisterRequest
import com.aaltareeq.mobile.shared.domain.Session
import com.aaltareeq.mobile.shared.domain.UserRole

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository(),
    private val deviceTokenRepository: DeviceTokenRepository = DeviceTokenRepository()
) : ViewModel() {
    private val _session = MutableLiveData<Session>()
    val session: LiveData<Session> = _session
    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    fun login(identifier: String, password: String, role: UserRole) {
        repository.login(
            identifier,
            password,
            role,
            onSuccess = {
                SessionStore.currentSession = it
                registerFirebaseToken()
                _session.postValue(it)
            },
            onError = { _error.postValue(it) }
        )
    }

    fun register(request: RegisterRequest) {
        repository.register(
            request,
            onSuccess = {
                SessionStore.currentSession = it
                registerFirebaseToken()
                _session.postValue(it)
            },
            onError = { _error.postValue(it) }
        )
    }

    private fun registerFirebaseToken() {
        deviceTokenRepository.registerSavedTokenAfterLogin { _error.postValue(it) }
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                deviceTokenRepository.registerToken(token) { _error.postValue(it) }
            }
            .addOnFailureListener { error ->
                _error.postValue(error.message ?: "Unable to read Firebase token.")
            }
    }
}
