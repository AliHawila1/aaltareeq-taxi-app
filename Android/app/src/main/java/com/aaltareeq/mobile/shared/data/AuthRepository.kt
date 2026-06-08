package com.aaltareeq.mobile.shared.data

import com.aaltareeq.mobile.shared.domain.RegisterRequest
import com.aaltareeq.mobile.shared.domain.Session
import com.aaltareeq.mobile.shared.domain.UserRole
import java.util.concurrent.Executors

class AuthRepository {
    private val executor = Executors.newSingleThreadExecutor()

    fun login(
        identifier: String,
        password: String,
        role: UserRole,
        onSuccess: (Session) -> Unit,
        onError: (String) -> Unit
    ) {
        executor.execute {
            try {
                val response = ApiClient.service.login(
                    LoginApiRequest(
                        identifier = identifier,
                        password = password,
                        role = role.name
                    )
                ).execute()

                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toSession()) }
                        ?: onError("Login returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Invalid login details."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to connect to the API."))
            }
        }
    }

    fun register(
        request: RegisterRequest,
        onSuccess: (Session) -> Unit,
        onError: (String) -> Unit
    ) {
        executor.execute {
            try {
                val response = ApiClient.service.register(
                    RegisterApiRequest(
                        fullName = request.fullName,
                        email = request.email,
                        phoneNumber = request.phoneNumber,
                        password = request.password,
                        role = request.role.name,
                        driverLicense = request.driverLicense,
                        vehicleType = request.vehicleType,
                        vehicleNumber = request.vehicleNumber
                    )
                ).execute()

                if (response.isSuccessful) {
                    response.body()?.let { onSuccess(it.toSession()) }
                        ?: onError("Registration returned an empty response.")
                } else {
                    onError(ApiClient.errorMessage(response, "Unable to register."))
                }
            } catch (error: Exception) {
                onError(ApiClient.failureMessage(error, "Unable to connect to the API."))
            }
        }
    }

    private fun AuthApiResponse.toSession(): Session {
        return Session(
            token = token,
            userId = userId,
            role = UserRole.valueOf(role),
            fullName = fullName,
            phoneNumber = phoneNumber
        )
    }
}
