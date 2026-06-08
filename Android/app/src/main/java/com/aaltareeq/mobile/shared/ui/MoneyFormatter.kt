package com.aaltareeq.mobile.shared.ui

import java.text.NumberFormat
import java.util.Locale

object MoneyFormatter {
    fun lbp(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US)
        formatter.maximumFractionDigits = 0
        return "${formatter.format(amount)} LBP"
    }
}
