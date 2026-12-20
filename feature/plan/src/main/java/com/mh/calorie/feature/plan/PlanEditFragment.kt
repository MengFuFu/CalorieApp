package com.mh.calorie.feature.plan

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.mh.calorie.core.designsystem.widget.WeightRulerView
import com.mh.calorie.core.model.GoalChoice
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.feature.plan.databinding.FragmentPlanEditBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@AndroidEntryPoint
class PlanEditFragment : Fragment(R.layout.fragment_plan_edit) {

    private val viewModel: PlanEditViewModel by viewModels()
    private var _binding: FragmentPlanEditBinding? = null
    private val binding get() = _binding!!

    private var initialized = false
    private var goal: GoalChoice = GoalChoice.MAINTAIN
    private var targetKg = 60f
    private var weeklyRate = 0.8f
    private var startKg = 55f

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlanEditBinding.bind(view)

        binding.rbLose.text = GoalChoice.LOSE_FAT.label
        binding.rbGain.text = GoalChoice.GAIN_MUSCLE.label
        binding.rbShape.text = GoalChoice.SHAPE.label
        binding.rbMaintain.text = GoalChoice.MAINTAIN.label
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }

        binding.rgGoal.setOnCheckedChangeListener { _, id ->
            goal = when (id) {
                R.id.rbLose -> GoalChoice.LOSE_FAT
                R.id.rbGain -> GoalChoice.GAIN_MUSCLE
                R.id.rbShape -> GoalChoice.SHAPE
                else -> GoalChoice.MAINTAIN
            }
        }

        binding.ruler.setRange(30f, 200f)
        binding.ruler.onValueChanged = { value ->
            targetKg = value
            binding.tvTargetWeight.text = formatKg(value)
            updateDays()
        }

        binding.slider.valueFrom = 0f
        binding.slider.valueTo = 1.5f
        binding.slider.stepSize = 0.1f
        binding.slider.addOnChangeListener { _, value, _ ->
            weeklyRate = value
            binding.tvWeeklyRate.text = formatRate(value)
            updateDays()
        }

        binding.btnSave.setOnClickListener {
            viewModel.save(goal, targetKg, weeklyRate, planDays())
        }
        binding.btnSave.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.profile.collect { profile ->
                        if (profile != null && !initialized) {
                            init(profile)
                            binding.btnSave.isEnabled = true
                        }
                    }
                }
                launch {
                    viewModel.saved.collect {
                        findNavController().popBackStack()
                    }
                }
                launch {
                    viewModel.saving.collect { saving ->
                        binding.btnSave.isEnabled = initialized && !saving
                    }
                }
                launch {
                    viewModel.error.collect {
                        Toast.makeText(
                            requireContext(),
                            R.string.plan_edit_save_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun init(profile: UserProfile) {
        initialized = true
        startKg = profile.startWeightKg
        targetKg = profile.targetWeightKg
        weeklyRate = profile.weeklyRateKg
        goal = profile.goal

        binding.rgGoal.check(
            when (goal) {
                GoalChoice.LOSE_FAT -> R.id.rbLose
                GoalChoice.GAIN_MUSCLE -> R.id.rbGain
                GoalChoice.SHAPE -> R.id.rbShape
                GoalChoice.MAINTAIN -> R.id.rbMaintain
            }
        )
        binding.ruler.setValue(targetKg, notify = false)
        binding.tvTargetWeight.text = formatKg(targetKg)

        binding.slider.value = weeklyRate.coerceIn(0f, 1.5f)
        binding.tvWeeklyRate.text = formatRate(weeklyRate)
        updateDays()
    }

    private fun updateDays() {
        binding.tvPlanDays.text = getString(R.string.plan_edit_days, planDays())
    }

    private fun planDays(): Int {
        val diff = abs(targetKg - startKg)
        return if (weeklyRate <= 0.05f) 90
        else ((diff / weeklyRate) * 7).roundToInt().coerceIn(7, 90)
    }

    private fun formatKg(value: Float): String =
        String.format(Locale.US, "%.1f kg", value)

    private fun formatRate(value: Float): String =
        String.format(Locale.US, "%.1f kg / 周", value)
}