package com.aaltareeq.mobile.notifications

import com.aaltareeq.mobile.shared.data.ApiClient
import com.aaltareeq.mobile.shared.data.SetDeviceTokenApiRequest
import com.aaltareeq.mobile.shared.data.SessionStore

class DeviceTokenRepository {
    fun registerToken(token: String, onError: ((String) -> Unit)? = null) {
        SessionStore.firebaseToken = token

        if (SessionStore.currentSession?.token.isNullOrBlank()) {
            return
        }

        Thread {
            try {
                val response = ApiClient.service.setDeviceToken(SetDeviceTokenApiRequest(token)).execute()

                if (!response.isSuccessful) {
                    onError?.invoke(ApiClient.errorMessage(response, "Unable to save Firebase device token."))
                }
            } catch (error: Exception) {
                onError?.invoke(ApiClient.failureMessage(error, "Unable to save Firebase device token."))
            }
        }.start()
    }

    fun registerSavedTokenAfterLogin(onError: ((String) -> Unit)? = null) {
        SessionStore.firebaseToken?.let { token ->
            registerToken(token, onError)
        }
    }
}
