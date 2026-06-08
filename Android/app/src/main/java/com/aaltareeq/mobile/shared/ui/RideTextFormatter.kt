package com.aaltareeq.mobile.shared.ui

object RideTextFormatter {
    fun date(value: String?): String {
        if (value.isNullOrBlank()) return "-"
        val clean = value.substringBefore('.').substringBefore('+').replace('T', ' ')
        return clean.ifBlank { "-" }
    }

    fun status(value: String): String {
        return value.ifBlank { "Ride" }
    }

    fun eta(value: Int?): String {
        if (value == null) return "-"
        val minutes = ((value + 59) / 60).coerceAtLeast(1)
        return "$minutes min"
    }
}
