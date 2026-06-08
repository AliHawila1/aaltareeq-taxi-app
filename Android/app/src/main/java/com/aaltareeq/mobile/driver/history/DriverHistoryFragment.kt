package com.aaltareeq.mobile.driver.history

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.driver.DriverDashboardFragment
import com.aaltareeq.mobile.driver.DriverRide
import com.aaltareeq.mobile.driver.DriverViewModel
import com.aaltareeq.mobile.shared.ui.MoneyFormatter
import com.aaltareeq.mobile.shared.ui.PhoneDialer
import com.aaltareeq.mobile.shared.ui.RideTextFormatter

class DriverHistoryFragment : Fragment(R.layout.fragment_driver_history) {
    private val viewModel: DriverViewModel by viewModels()

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val list = view.findViewById<LinearLayout>(R.id.driverHistoryList)
        val emptyText = view.findViewById<TextView>(R.id.driverHistoryEmpty)
        val swipeDetector = GestureDetector(requireContext(), object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean = true

            override fun onFling(
                start: MotionEvent?,
                end: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                val startX = start?.x ?: return false
                val startY = start.y
                val deltaX = end.x - startX
                val deltaY = end.y - startY
                val isLeftSwipe = deltaX < -SWIPE_DISTANCE
                val isMostlyHorizontal = kotlin.math.abs(deltaX) > kotlin.math.abs(deltaY)
                val isFastEnough = kotlin.math.abs(velocityX) > SWIPE_VELOCITY

                if (isLeftSwipe && isMostlyHorizontal && isFastEnough) {
                    returnToDashboard()
                    return true
                }

                return false
            }
        })

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    returnToDashboard()
                }
            }
        )

        view.findViewById<Button>(R.id.driverHistoryBackButton).setOnClickListener {
            returnToDashboard()
        }
        view.findViewById<View>(R.id.driverHistoryRoot).setOnTouchListener { _, event ->
            swipeDetector.onTouchEvent(event)
            false
        }
        view.findViewById<ScrollView>(R.id.driverHistoryScroll).setOnTouchListener { _, event ->
            swipeDetector.onTouchEvent(event)
            false
        }
        list.setOnTouchListener { _, event ->
            swipeDetector.onTouchEvent(event)
            false
        }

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

    private fun returnToDashboard() {
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, DriverDashboardFragment())
        }
    }

    private fun historyRow(ride: DriverRide): View {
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

            val riderPhone = PhoneDialer.formatLebaneseNumber(ride.riderPhoneNumber) ?: "-"
            addView(label("${RideTextFormatter.status(ride.status)} trip", true))
            addView(label("Rider: ${ride.riderName.ifBlank { "-" }}", false))
            addView(label("Phone: $riderPhone", false))
            addView(label("From: ${ride.pickupAddress.ifBlank { getString(R.string.pickup_location) }}", false))
            addView(label("To: ${ride.destinationAddress.ifBlank { getString(R.string.destination) }}", false))
            addView(label("Fare: ${MoneyFormatter.lbp(ride.fareAmount)}", false))
            addView(label("Date: ${RideTextFormatter.date(ride.completedAt ?: ride.cancelledAt ?: ride.requestedAt)}", false))
            addView(label("Rider rating: ${ride.driverRating?.let { "$it/5" } ?: "Not rated"}", false))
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

    private companion object {
        private const val SWIPE_DISTANCE = 120
        private const val SWIPE_VELOCITY = 120
    }
}
