package com.aaltareeq.mobile.shared.domain

data class Session(
    val token: String,
    val userId: String,
    val role: UserRole,
    val fullName: String,
    val phoneNumber: String?
)
