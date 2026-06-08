package com.aaltareeq.mobile.rider.account

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.aaltareeq.mobile.R
import com.aaltareeq.mobile.auth.LoginFragment
import com.aaltareeq.mobile.shared.data.ApiClient
import com.aaltareeq.mobile.shared.data.ProfileImageStore
import com.aaltareeq.mobile.shared.data.SessionStore
import com.aaltareeq.mobile.shared.data.UpdateProfileApiRequest
import com.aaltareeq.mobile.shared.domain.Session
import com.aaltareeq.mobile.shared.domain.UserRole

class RiderAccountFragment : Fragment(R.layout.fragment_rider_account) {
    private var profileImage: ImageView? = null

    private val profileImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val session = SessionStore.currentSession ?: return@registerForActivityResult
        if (uri != null) {
            val savedUri = ProfileImageStore.save(requireContext(), session.userId, uri)
            profileImage?.setImageURI(savedUri)
            profileImage?.setPadding(0, 0, 0, 0)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val session = SessionStore.currentSession ?: return
        profileImage = view.findViewById(R.id.accountProfileImage)
        val nameInput = view.findViewById<EditText>(R.id.accountNameInput)
        val phoneInput = view.findViewById<EditText>(R.id.accountPhoneInput)

        view.findViewById<TextView>(R.id.accountName).text = session.fullName
        view.findViewById<TextView>(R.id.accountPhone).text =
            session.phoneNumber?.ifBlank { null } ?: getString(R.string.phone_number_unavailable)
        nameInput.setText(session.fullName)
        phoneInput.setText(session.phoneNumber.orEmpty())

        ProfileImageStore.imageUri(requireContext(), session.userId)?.let { uri ->
            profileImage?.setImageURI(uri)
            profileImage?.setPadding(0, 0, 0, 0)
        }

        profileImage?.setOnClickListener {
            profileImageLauncher.launch("image/*")
        }

        view.findViewById<Button>(R.id.editProfileButton).setOnClickListener {
            saveProfile(nameInput.text.toString(), phoneInput.text.toString())
        }

        view.findViewById<Button>(R.id.accountLogoutButton).setOnClickListener {
            logout()
        }
    }

    private fun saveProfile(fullName: String, phoneNumber: String) {
        if (fullName.isBlank()) {
            Toast.makeText(requireContext(), R.string.full_name_required, Toast.LENGTH_LONG).show()
            return
        }

        Thread {
            try {
                val response = ApiClient.service.updateProfile(
                    UpdateProfileApiRequest(fullName.trim(), phoneNumber.ifBlank { null })
                ).execute()
                activity?.runOnUiThread {
                    if (response.isSuccessful) {
                        val body = response.body()
                        if (body != null) {
                            SessionStore.currentSession = Session(
                                token = body.token,
                                userId = body.userId,
                                role = UserRole.valueOf(body.role),
                                fullName = body.fullName,
                                phoneNumber = body.phoneNumber
                            )
                            view?.findViewById<TextView>(R.id.accountName)?.text = body.fullName
                            view?.findViewById<TextView>(R.id.accountPhone)?.text =
                                body.phoneNumber?.ifBlank { null } ?: getString(R.string.phone_number_unavailable)
                            Toast.makeText(requireContext(), R.string.profile_saved, Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(requireContext(), ApiClient.errorMessage(response, "Unable to save profile."), Toast.LENGTH_LONG).show()
                    }
                }
            } catch (error: Exception) {
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), ApiClient.failureMessage(error, "Unable to save profile."), Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun logout() {
        SessionStore.currentSession = null
        requireActivity().supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragmentContainer, LoginFragment())
        }
    }
}
