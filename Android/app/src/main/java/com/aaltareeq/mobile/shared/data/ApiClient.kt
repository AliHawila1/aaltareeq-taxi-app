package com.aaltareeq.mobile.shared.data

import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    const val BASE_URL = "http://10.0.2.2:5000"

    private val httpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val token = SessionStore.currentSession?.token
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                .apply {
                    if (!token.isNullOrBlank()) {
                        header("Authorization", "Bearer $token")
                    }
                }
                .build()
            chain.proceed(request)
        }
        .build()

    private val googleHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .build()

    val service: ApiService = Retrofit.Builder()
        .baseUrl("$BASE_URL/")
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)

    val googleRoutesService: GoogleRoutesApiService = Retrofit.Builder()
        .baseUrl("https://routes.googleapis.com/")
        .client(googleHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GoogleRoutesApiService::class.java)

    fun <T> errorMessage(response: Response<T>, fallback: String): String {
        return response.errorBody()?.use { body ->
            body.string().ifBlank { fallback }
        } ?: fallback
    }

    fun failureMessage(error: Exception, fallback: String): String {
        return error.message ?: fallback
    }
}
