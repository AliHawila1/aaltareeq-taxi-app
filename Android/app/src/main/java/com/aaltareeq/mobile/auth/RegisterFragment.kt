package com.aaltareeq.mobile.auth

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.driver.DriverDashboardFragment
import com.aaltareeq.mobile.rider.RiderShellFragment
import com.aaltareeq.mobile.shared.domain.RegisterRequest
import com.aaltareeq.mobile.shared.domain.Session
import com.aaltareeq.mobile.shared.domain.UserRole

class RegisterFragment : Fragment(R.layout.fragment_register) {
    private val viewModel: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val roleGroup = view.findViewById<RadioGroup>(R.id.registerRoleGroup)
        val driverFields = view.findViewById<View>(R.id.driverFields)

        roleGroup.setOnCheckedChangeListener { _, checkedId ->
            driverFields.isVisible = checkedId == R.id.registerDriverRole
        }

        view.findViewById<Button>(R.id.createAccountButton).setOnClickListener {
            val role = if (roleGroup.checkedRadioButtonId == R.id.registerDriverRole) UserRole.Driver else UserRole.Rider
            viewModel.register(
                RegisterRequest(
                    fullName = view.findViewById<EditText>(R.id.fullNameInput).text.toString(),
                    email = view.findViewById<EditText>(R.id.emailInput).text.toString(),
                    phoneNumber = view.findViewById<EditText>(R.id.phoneInput).text.toString(),
                    password = view.findViewById<EditText>(R.id.registerPasswordInput).text.toString(),
                    role = role,
                    driverLicense = view.findViewById<EditText>(R.id.licenseInput).text.toString(),
                    vehicleType = view.findViewById<EditText>(R.id.vehicleTypeInput).text.toString(),
                    vehicleNumber = view.findViewById<EditText>(R.id.vehiclePlateInput).text.toString()
                )
            )
        }

        viewModel.session.observe(viewLifecycleOwner) { session ->
            showHome(session)
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }
    }

    private fun showHome(session: Session) {
        parentFragmentManager.popBackStack()
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.fragmentContainer,
                if (session.role == UserRole.Driver) DriverDashboardFragment() else RiderShellFragment()
            )
        }
    }
}
