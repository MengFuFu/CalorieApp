package com.mh.calorie.feature.plan

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.mh.calorie.core.navigation.MomoRoute
import com.mh.calorie.feature.plan.databinding.FragmentPlanBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@AndroidEntryPoint
class PlanFragment : Fragment(R.layout.fragment_plan) {

    private val viewModel: PlanViewModel by viewModels()
    private var _binding: FragmentPlanBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlanBinding.bind(view)

        binding.btnEditPlan.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.PLAN_EDIT))
        }
        binding.btnFasting.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.FASTING_HOME))
        }
        binding.btnSport.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.SPORT_LIBRARY))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun render(state: PlanUiState) {
        val b = binding
        b.tvGoalLabel.text = if (state.onboarded) {
            state.goalLabel
        } else {
            getString(R.string.plan_goal_empty)
        }
        b.tvPlanMeta.text = if (state.onboarded) {
            getString(R.string.plan_meta, state.planDays, formatRate(state.weeklyRateKg))
        } else {
            getString(R.string.plan_meta_empty)
        }
        b.tvStartWeight.text = formatKg(state.startWeightKg)
        b.tvCurrentWeight.text = formatKg(state.currentWeightKg)
        b.tvTargetWeight.text = formatKg(state.targetWeightKg)
        b.tvWeightProgress.text = getString(
            R.string.plan_progress,
            (state.weightProgress * 100f).roundToInt()
        )
        b.progressWeight.progress = (state.weightProgress * 100f).roundToInt()

        b.tvCaloriesLeft.text = if (state.kcalOver > 0f) {
            getString(R.string.plan_kcal_over, formatKcal(state.kcalOver))
        } else {
            getString(R.string.plan_kcal_left, formatKcal(state.kcalLeft))
        }
        b.tvCaloriesDetail.text = getString(
            R.string.plan_kcal_detail,
            formatKcal(state.eatenKcal),
            formatKcal(state.target.calorieKcal)
        )
        b.progressCalories.progress = (state.calorieProgress * 100f).roundToInt()

        b.tvCarbValue.text = getString(
            R.string.plan_macro_value,
            formatGram(state.eatenCarbG),
            formatGram(state.target.carbG)
        )
        b.tvProteinValue.text = getString(
            R.string.plan_macro_value,
            formatGram(state.eatenProteinG),
            formatGram(state.target.proteinG)
        )
        b.tvFatValue.text = getString(
            R.string.plan_macro_value,
            formatGram(state.eatenFatG),
            formatGram(state.target.fatG)
        )

        if (state.fastingActive) {
            b.tvFastingStatus.text = getString(R.string.plan_fasting_status_active)
            b.tvFastingPlan.text = getString(R.string.plan_fasting_active, state.fastingPlanLabel)
            b.tvFastingDetail.text = getString(
                R.string.plan_fasting_detail_active,
                formatDuration(state.fastingElapsedMinutes),
                state.fastingTargetMinutes / 60
            )
            b.btnFasting.setText(R.string.plan_fasting_view)
        } else {
            b.tvFastingStatus.text = getString(R.string.plan_fasting_status_idle)
            b.tvFastingPlan.text = getString(R.string.plan_fasting_idle)
            b.tvFastingDetail.text = getString(R.string.plan_fasting_detail_idle)
            b.btnFasting.setText(R.string.plan_fasting_action)
        }
        b.progressFasting.progress = (state.fastingProgress * 100f).roundToInt()

        b.tvSportToday.text = getString(R.string.plan_sport_today, formatKcal(state.todaySportKcal))
        b.tvSportWeek.text = getString(
            R.string.plan_sport_week,
            formatKcal(state.weekSportKcal),
            state.todaySportCount
        )
    }

    private fun formatKg(v: Float): String = String.format(Locale.US, "%.1f kg", v)

    private fun formatRate(v: Float): String = String.format(Locale.US, "%.1f", v)

    private fun formatKcal(v: Float): String = v.roundToInt().toString()

    private fun formatGram(v: Float): String =
        if (abs(v - v.roundToInt()) < 0.05f) {
            v.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", v)
        }

    private fun formatDuration(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) {
            String.format(Locale.US, "%d 小时 %02d 分", h, m)
        } else {
            String.format(Locale.US, "%d 分", m)
        }
    }
}