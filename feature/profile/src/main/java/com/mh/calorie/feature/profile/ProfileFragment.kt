package com.mh.calorie.feature.profile

import android.net.Uri
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.content.getSystemService
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.mh.calorie.feature.profile.R
import com.mh.calorie.core.domain.repository.AuthRepository
import com.mh.calorie.core.navigation.MomoRoute
import com.mh.calorie.feature.profile.databinding.FragmentProfileBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 「我的」页：账号信息 + 四个功能分组，除退出登录外都先弹提示 */
@AndroidEntryPoint
class ProfileFragment : Fragment(R.layout.fragment_profile) {

    @Inject
    lateinit var authRepo: AuthRepository

    private var currentUser: String? = null

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentProfileBinding.bind(view)

        bindRows()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                authRepo.observeCurrentUser().collect {
                    currentUser = it
                    renderUser()
                }
            }
        }

        binding.btnCopyId.setOnClickListener { copyId() }
        binding.rowLogout.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                authRepo.logout()
                Toast.makeText(requireContext(), R.string.profile_logged_out, Toast.LENGTH_SHORT).show()
                findNavController().navigate(Uri.parse(MomoRoute.AUTH_LOGIN))
            }
        }
    }

    private fun renderUser() {
        val account = currentUser
        val name = if (account.isNullOrBlank()) {
            getString(R.string.profile_guest)
        } else {
            getString(R.string.profile_user_name, account)
        }
        binding.tvUserName.text = name
        binding.tvUserId.text =
            getString(R.string.profile_id_format, account ?: getString(R.string.profile_guest))
    }

    private fun bindRows() {
        // 这些页还没做，先统一提示
        listOf(
            binding.rowMall, binding.rowFriends, binding.rowFridge, binding.rowLock,
            binding.rowAlarm, binding.rowCanIEat, binding.rowFoodPk, binding.rowScan,
            binding.rowRecipe, binding.rowWidget, binding.rowTheme, binding.rowNotice,
            binding.rowSettings, binding.rowChallenge, binding.rowEditProfile,
            binding.rowBind, binding.rowEmergency, binding.rowMinor,
            binding.rowSurvey, binding.rowFeedback, binding.rowService, binding.rowAbout
        ).forEach { row ->
            row.setOnClickListener { toastComingSoon() }
        }
    }

    private fun copyId() {
        val id = currentUser.orEmpty()
        if (id.isEmpty()) return
        requireContext().getSystemService<ClipboardManager>()
            ?.setPrimaryClip(ClipData.newPlainText("id", id))
        Toast.makeText(requireContext(), R.string.profile_id_copied, Toast.LENGTH_SHORT).show()
    }

    private fun toastComingSoon() {
        Toast.makeText(requireContext(), R.string.profile_coming_soon, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}