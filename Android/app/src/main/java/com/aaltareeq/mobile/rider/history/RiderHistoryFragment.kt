package com.aaltareeq.mobile.rider.history

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.rider.RiderRide
import com.aaltareeq.mobile.rider.RiderViewModel
import com.aaltareeq.mobile.shared.ui.MoneyFormatter
import com.aaltareeq.mobile.shared.ui.RideTextFormatter

class RiderHistoryFragment : Fragment(R.layout.fragment_rider_history) {
    private val viewModel: RiderViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val list = view.findViewById<LinearLayout>(R.id.rideHistoryList)
        val emptyText = view.findViewById<TextView>(R.id.rideHistoryEmpty)

        viewModel.rideHistory.observe(viewLifecycleOwner) { rides ->
            list.removeAllViews()
            emptyText.visibility = if (rides.isEmpty()) View.VISIBLE else View.GONE
            rides.forEach { list.addView(historyRow(it)) }
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }

        viewModel.loadRideHistory()
    }

    private fun historyRow(ride: RiderRide): View {
        val context = requireContext()
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(context, R.drawable.bg_panel)
            setPadding(18.dp(), 16.dp(), 18.dp(), 16.dp())
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 12.dp())
            layoutParams = params

            addView(label("${RideTextFormatter.status(ride.status)} ride", true))
            addView(label("Driver: ${ride.driverName.ifBlank { "Not assigned" }}", false))
            addView(label("From: ${ride.pickupAddress.ifBlank { getString(R.string.pickup_location) }}", false))
            addView(label("To: ${ride.destinationAddress.ifBlank { getString(R.string.destination) }}", false))
            addView(label("Fare: ${ride.fareAmount?.let(MoneyFormatter::lbp) ?: "-"}", false))
            addView(label("Date: ${RideTextFormatter.date(ride.completedAt ?: ride.cancelledAt ?: ride.requestedAt)}", false))
            addView(label("Rating: ${ride.driverRating?.let { "$it/5" } ?: "Not rated"}", false))
        }
    }

    private fun label(text: String, header: Boolean): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            setTextColor(ContextCompat.getColor(requireContext(), if (header) R.color.text_primary else R.color.text_secondary))
            textSize = if (header) 18f else 14f
            typeface = ResourcesCompat.getFont(requireContext(), R.font.poppins_semibold)
            setPadding(0, 0, 0, 6.dp())
        }
    }

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()
}
