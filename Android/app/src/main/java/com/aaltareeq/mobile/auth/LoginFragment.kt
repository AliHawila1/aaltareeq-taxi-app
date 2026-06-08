package com.aaltareeq.mobile.auth

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.driver.DriverDashboardFragment
import com.aaltareeq.mobile.rider.RiderShellFragment
import com.aaltareeq.mobile.shared.domain.Session
import com.aaltareeq.mobile.shared.domain.UserRole

class LoginFragment : Fragment(R.layout.fragment_login) {
    private val viewModel: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val identifierInput = view.findViewById<EditText>(R.id.identifierInput)
        val passwordInput = view.findViewById<EditText>(R.id.passwordInput)
        val roleGroup = view.findViewById<RadioGroup>(R.id.roleGroup)

        view.findViewById<Button>(R.id.loginButton).setOnClickListener {
            val role = if (roleGroup.checkedRadioButtonId == R.id.driverRole) UserRole.Driver else UserRole.Rider
            viewModel.login(identifierInput.text.toString(), passwordInput.text.toString(), role)
        }

        view.findViewById<Button>(R.id.registerButton).setOnClickListener {
            parentFragmentManager.commit {
                setReorderingAllowed(true)
                replace(R.id.fragmentContainer, RegisterFragment())
                addToBackStack(null)
            }
        }

        viewModel.session.observe(viewLifecycleOwner) { session ->
            showHome(session)
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }
    }

    private fun showHome(session: Session) {
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.fragmentContainer,
                if (session.role == UserRole.Driver) DriverDashboardFragment() else RiderShellFragment()
            )
        }
    }
}
