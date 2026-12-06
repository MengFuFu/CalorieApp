package com.mh.calorie.feature.steps

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.mh.calorie.core.domain.repository.StepRepository
import com.mh.calorie.core.model.StepAvailability
import com.mh.calorie.core.model.StepCount
import com.mh.calorie.core.ui.time.startDateChangeTicker
import com.mh.calorie.feature.steps.databinding.FragmentStepsBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class StepsFragment : Fragment(R.layout.fragment_steps) {

    @Inject
    lateinit var stepRepo: StepRepository

    private var _binding: FragmentStepsBinding? = null
    private val binding get() = _binding!!

    /** 当前视图：日 / 周 / 月 */
    private var range = Range.DAY

    /** 窗口的结束日期（不能超过今天） */
    private var anchor: LocalDate = LocalDate.now()

    private var recent: List<StepCount> = emptyList()
    private var goal: Int = DEFAULT_GOAL

    /** 数据源可用性；不可用时界面显示提示而不是 0 */
    private var availability: StepAvailability = StepAvailability.OK

    /** 授权结果回来后才算真正可用，所以放在 launcher 里 refresh */
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            stepRepo.refresh()
            toast(getString(R.string.steps_refresh_done))
        } else {
            toast(getString(R.string.steps_permission_denied))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentStepsBinding.bind(view)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.segRange.setItems(
            listOf(
                getString(R.string.steps_range_day),
                getString(R.string.steps_range_week),
                getString(R.string.steps_range_month)
            )
        )
        binding.segRange.onSelected = { index ->
            range = Range.entries[index]
            render()
        }
        binding.btnPrevDay.setOnClickListener { shift(-1) }
        binding.btnNextDay.setOnClickListener { shift(1) }
        binding.rowGoal.setOnClickListener { showGoalDialog() }
        binding.rowExplain.setOnClickListener { showExplainDialog() }
        binding.rowPermission.setOnClickListener { requestPermission() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stepRepo.observeRecent(RECENT_DAYS).collect { list ->
                    recent = list
                    render()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stepRepo.observeGoal().collect { value ->
                    goal = value
                    render()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stepRepo.observeAvailability().collect { state ->
                    availability = state
                    render()
                }
            }
        }

        // 跨天：前台探针发现日期变化 → 通知仓储把今天清零 → 窗口跟着滚到新的一天
        startDateChangeTicker { newDate ->
            anchor = newDate
            stepRepo.onDateRolledOver()
            render()
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // ------------------------------------------------------------ 渲染

    private fun render() {
        if (_binding == null) return

        val days = windowDays()
        val inWindow = recent.filter { !it.date.isBefore(days.first()) && !it.date.isAfter(days.last()) }
        val totalSteps = inWindow.sumOf { it.steps }
        val distance = inWindow.sumOf { it.distanceKm.toDouble() }
        val kcal = inWindow.sumOf { it.kcal.toDouble() }

        // 日视图：今天的目标就是 goal；周/月视图：按「每天都要达标」折算成总目标
        val target = when (range) {
            Range.DAY -> goal.toFloat()
            Range.WEEK, Range.MONTH -> goal.toFloat() * days.size
        }
        binding.ring.setProgress(if (target <= 0f) 0f else totalSteps / target)

        // 读不到传感器时不要显示 0，否则和「今天真没走」分不开
        if (availability == StepAvailability.OK) {
            binding.tvSteps.text = totalSteps.toString()
            binding.tvGoal.text = getString(R.string.steps_goal_value, goal)
        } else {
            binding.tvSteps.text = "--"
            binding.tvGoal.text = availabilityHint()
        }
        binding.tvDistance.text = String.format(Locale.US, "%.1f", distance)
        binding.tvKcal.text = kcal.roundToInt().toString()
        binding.tvRange.text = rangeLabel(days.first(), days.last())

        binding.tvGoalRow.text = getString(R.string.steps_daily_goal_value, goal)
        binding.tvPermissionRow.text =
            if (hasPermission() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) ""
            else getString(R.string.steps_permission_value)

        // 明天以后没有数据，按钮置灰（点也没用，避免越翻越空）
        binding.btnNextDay.isEnabled = anchor.isBefore(LocalDate.now())
        binding.btnNextDay.alpha = if (binding.btnNextDay.isEnabled) 1f else 0.3f
    }

    /** 当前窗口包含的日期（升序），跨天算清楚才不会漏掉边界那天 */
    private fun windowDays(): List<LocalDate> {
        val span = when (range) {
            Range.DAY -> 0L
            Range.WEEK -> 6L
            Range.MONTH -> 29L
        }
        val end = anchor.coerceAtMost(LocalDate.now())
        val start = end.minusDays(span)
        return generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(end) }
            .toList()
    }

    private fun rangeLabel(start: LocalDate, end: LocalDate): String = when (range) {
        Range.DAY -> MONTH_DAY.format(end)
        Range.WEEK -> "${MONTH_DAY.format(start)}-${MONTH_DAY.format(end)}"
        Range.MONTH -> "${end.year}年${end.monthValue}月"
    }

    private fun shift(direction: Int) {
        val step = when (range) {
            Range.DAY -> 1L
            Range.WEEK -> 7L
            Range.MONTH -> 30L
        }
        val next = anchor.plusDays(step * direction)
        // 不允许翻到未来：翻过头就停在今天
        anchor = if (next.isAfter(LocalDate.now())) LocalDate.now() else next
        render()
    }

    // ------------------------------------------------------------ 交互

    private fun showGoalDialog() {
        val options = intArrayOf(3000, 5000, 8000, 10000)
        val checked = options.indexOfFirst { it == goal }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.steps_goal_dialog_title)
            .setSingleChoiceItems(
                options.map { getString(R.string.steps_daily_goal_value, it) }.toTypedArray(),
                checked
            ) { dialog, which ->
                viewLifecycleOwner.lifecycleScope.launch {
                    stepRepo.setGoal(options[which])
                    toast(getString(R.string.steps_goal_dialog_done, options[which]))
                }
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showExplainDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.steps_explain_dialog_title)
            .setMessage(R.string.steps_explain_dialog_body)
            .setPositiveButton(R.string.steps_refetch) { _, _ ->
                stepRepo.recalibrate()
                Toast.makeText(requireContext(), R.string.steps_recalibrated, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun requestPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            toast(getString(R.string.steps_no_sensor))
            return
        }
        if (hasPermission()) {
            stepRepo.refresh()
            toast(getString(R.string.steps_refresh_done))
            return
        }
        if (!stepRepo.hasStepSensor()) {
            toast(getString(R.string.steps_no_sensor))
            return
        }
        permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
    }

    private fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(
                    requireContext(),
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun availabilityHint(): String = when (availability) {
        StepAvailability.OK -> ""
        StepAvailability.NO_SENSOR -> getString(R.string.steps_no_sensor)
        StepAvailability.PERMISSION_REQUIRED -> getString(R.string.steps_permission_hint)
    }

    private fun toast(text: String) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }

    private enum class Range { DAY, WEEK, MONTH }

    private companion object {
        const val DEFAULT_GOAL = 5000
        /** 一次取够 30 天，日/周/月三种视图都够用，翻月不用重新订阅 */
        const val RECENT_DAYS = 60
        val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    }
}