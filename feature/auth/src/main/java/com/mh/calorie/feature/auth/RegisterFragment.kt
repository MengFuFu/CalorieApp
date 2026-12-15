package com.mh.calorie.feature.auth

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.mh.calorie.feature.auth.R
import com.mh.calorie.core.domain.repository.AuthRepository
import com.mh.calorie.core.navigation.MomoRoute
import com.mh.calorie.feature.auth.databinding.FragmentRegisterBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 注册页：账号 + 密码 + 确认密码 */
@AndroidEntryPoint
class RegisterFragment : Fragment(R.layout.fragment_register) {

    @Inject
    lateinit var authRepo: AuthRepository

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentRegisterBinding.bind(view)

        binding.btnClose.setOnClickListener { findNavController().navigateUp() }
        binding.tvGoLogin.setOnClickListener { findNavController().navigateUp() }
        binding.btnRegister.setOnClickListener { doRegister() }
    }

    private fun doRegister() {
        val account = binding.etAccount.text.toString()
        val password = binding.etPassword.text.toString()
        val confirm = binding.etConfirm.text.toString()

        viewLifecycleOwner.lifecycleScope.launch {
            binding.btnRegister.isEnabled = false
            val error = authRepo.register(account, password, confirm)
            binding.btnRegister.isEnabled = true

            if (error != null) {
                Toast.makeText(requireContext(), error.messageRes, Toast.LENGTH_SHORT).show()
                return@launch
            }

            // 把账号回传给登录页，省得再手输一遍
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(RESULT_ACCOUNT to account.trim())
            )
            Toast.makeText(requireContext(), R.string.auth_register_ok, Toast.LENGTH_SHORT).show()

            val nav = findNavController()
            val currentId = nav.currentDestination?.id ?: return@launch

            val navOptions = NavOptions.Builder()
                .setPopUpTo(currentId, true)
                .build()

            nav.navigate(
                deepLink = Uri.parse(MomoRoute.ONBOARDING),
                navOptions = navOptions
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "auth_register_request"
        const val RESULT_ACCOUNT = "auth_register_account"
    }
}
