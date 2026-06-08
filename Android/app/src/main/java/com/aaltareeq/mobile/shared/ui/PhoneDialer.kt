package com.aaltareeq.mobile.shared.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.aaltareeq.mobile.R

object PhoneDialer {
    fun open(context: Context, phoneNumber: String?) {
        val number = formatLebaneseNumber(phoneNumber)
        if (number == null) {
            Toast.makeText(context, R.string.phone_number_unavailable, Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        context.startActivity(intent)
    }

    fun formatLebaneseNumber(phoneNumber: String?): String? {
        val cleaned = phoneNumber
            ?.trim()
            ?.filter { it.isDigit() || it == '+' }
            .orEmpty()

        if (cleaned.isBlank()) return null

        val digits = when {
            cleaned.startsWith("+961") -> cleaned.drop(4)
            cleaned.startsWith("00961") -> cleaned.drop(5)
            cleaned.startsWith("961") -> cleaned.drop(3)
            cleaned.startsWith("0") -> cleaned.drop(1)
            else -> cleaned
        }.filter { it.isDigit() }

        return digits.takeIf { it.isNotBlank() }?.let { "+961$it" }
    }
}
