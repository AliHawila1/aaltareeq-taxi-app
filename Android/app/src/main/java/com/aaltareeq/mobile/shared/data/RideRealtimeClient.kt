package com.aaltareeq.mobile.shared.data

import com.microsoft.signalr.HubConnection
import com.microsoft.signalr.HubConnectionBuilder
import com.microsoft.signalr.HubConnectionState
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.disposables.Disposable

class RideRealtimeClient(
    private val rideId: String,
    private val onRideUpdated: (DriverRideApiResponse) -> Unit,
    private val onError: (String) -> Unit = {}
) {
    private var hubConnection: HubConnection? = null
    private var startDisposable: Disposable? = null
    private var stopDisposable: Disposable? = null

    fun connect() {
        if (hubConnection != null) return

        val connection = HubConnectionBuilder.create("${ApiClient.BASE_URL}/hubs/rides")
            .withAccessTokenProvider(
                Single.defer {
                    val token = SessionStore.currentSession?.token
                    if (token.isNullOrBlank()) {
                        Single.error(IllegalStateException("Missing session token."))
                    } else {
                        Single.just(token)
                    }
                }
            )
            .build()

        connection.on(
            "RideUpdated",
            { ride -> onRideUpdated(ride) },
            DriverRideApiResponse::class.java
        )

        hubConnection = connection
        startDisposable = connection.start().subscribe(
            { connection.send("JoinRide", rideId) },
            { error -> onError(error.message ?: "Unable to connect to live ride updates.") }
        )
    }

    fun sendDriverLocation(latitude: Double, longitude: Double) {
        val connection = hubConnection ?: return
        if (connection.connectionState != HubConnectionState.CONNECTED) return

        try {
            connection.send("UpdateDriverLocation", rideId, latitude, longitude)
        } catch (error: Exception) {
            onError(error.message ?: "Unable to send live driver location.")
        }
    }

    fun disconnect() {
        startDisposable?.dispose()
        startDisposable = null
        stopDisposable?.dispose()
        stopDisposable = hubConnection?.stop()?.subscribe(
            {},
            { error -> onError(error.message ?: "Unable to stop live ride updates.") }
        )
        hubConnection = null
    }
}
