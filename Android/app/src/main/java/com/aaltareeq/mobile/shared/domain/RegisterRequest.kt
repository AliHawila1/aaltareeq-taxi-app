package com.aaltareeq.mobile.shared.domain

data class RegisterRequest(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val password: String,
    val role: UserRole,
    val driverLicense: String,
    val vehicleType: String,
    val vehicleNumber: String
)
