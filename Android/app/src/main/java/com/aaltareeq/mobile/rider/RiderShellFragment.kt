package com.aaltareeq.mobile.rider

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.rider.account.RiderAccountFragment
import com.aaltareeq.mobile.rider.history.RiderHistoryFragment
import com.aaltareeq.mobile.rider.home.RiderHomeFragment
import com.aaltareeq.mobile.rider.trip.RiderTripFragment

class RiderShellFragment : Fragment(R.layout.fragment_rider_shell) {
    private enum class Tab { Home, History, Account }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<TextView>(R.id.navHome).setOnClickListener { showHome() }
        view.findViewById<TextView>(R.id.navHistory).setOnClickListener { showHistory() }
        view.findViewById<TextView>(R.id.navAccount).setOnClickListener { showAccount() }

        if (savedInstanceState == null) {
            showHome()
        } else {
            selectTab(Tab.Home)
        }
    }

    fun showHome() {
        selectTab(Tab.Home)
        childFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.riderPageContainer, RiderHomeFragment())
        }
    }

    private fun showHistory() {
        selectTab(Tab.History)
        childFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.riderPageContainer, RiderHistoryFragment())
        }
    }

    private fun showAccount() {
        selectTab(Tab.Account)
        childFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.riderPageContainer, RiderAccountFragment())
        }
    }

    fun openTrip(ride: RiderRide) {
        selectTab(Tab.Home)
        childFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.riderPageContainer, RiderTripFragment.newInstance(ride))
        }
    }

    private fun selectTab(tab: Tab) {
        val selectedBackground = ContextCompat.getDrawable(requireContext(), R.drawable.bg_nav_item_active)
        val normalBackground = ContextCompat.getDrawable(requireContext(), R.drawable.bg_nav_item)
        val selectedColor = ContextCompat.getColor(requireContext(), R.color.on_primary)
        val normalColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        val tabs = listOf(
            Tab.Home to requireView().findViewById<TextView>(R.id.navHome),
            Tab.History to requireView().findViewById<TextView>(R.id.navHistory),
            Tab.Account to requireView().findViewById<TextView>(R.id.navAccount)
        )

        tabs.forEach { (item, textView) ->
            textView.background = if (item == tab) selectedBackground else normalBackground
            textView.setTextColor(if (item == tab) selectedColor else normalColor)
        }
    }
}
