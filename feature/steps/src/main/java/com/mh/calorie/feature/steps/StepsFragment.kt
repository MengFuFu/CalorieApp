package com.mh.calorie.feature.steps

import android.Manifest
import android.content.Intent
import android.icu.text.DateFormat.WEEKDAY
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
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
import android.provider.Settings
import android.widget.TextView
import com.google.android.material.button.MaterialButton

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

    /** 被永久拒绝（系统不再弹窗）后就只能引导去设置页 */
    private var permissionPermanentlyDenied = false

    /** 自动申请只做一次，避免每次进页面都弹 */
    private var autoAsked = false

    /** 授权结果回来后才算真正可用，所以放在 launcher 里 refresh */
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            stepRepo.refresh()
            toast(getString(R.string.steps_refresh_done))
        } else {
            // 拒绝后据 shouldShowRequestPermissionRationale 判断是否"不再询问"
            permissionPermanentlyDenied = !shouldShowRequestPermissionRationale(
                Manifest.permission.ACTIVITY_RECOGNITION
            )
            render()
            if (permissionPermanentlyDenied) showPermissionSettingsDialog()
            else toast(getString(R.string.steps_permission_denied))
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
        binding.rowGoal.setOnClickListener { showGoalSheet() }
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

        // 目标弹窗回传结果：弹窗只负责收集输入，写库留在这里
        parentFragmentManager.setFragmentResultListener(
            StepsGoalSheet.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val value = bundle.getInt(StepsGoalSheet.RESULT_GOAL, 0)
            if (value > 0) {
                viewLifecycleOwner.lifecycleScope.launch {
                    stepRepo.setGoal(value)
                    toast(getString(R.string.steps_goal_dialog_done, value))
                }
            }
        }

        // 跨天：前台探针发现日期变化 → 通知仓储把今天清零 → 窗口跟着滚到新的一天
        startDateChangeTicker { newDate ->
            anchor = newDate
            stepRepo.onDateRolledOver()
            render()
        }

        // 首次进入自动申请：满足"主动弹窗"，同时避免反复打扰
        if (!autoAsked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !hasPermission() && stepRepo.hasStepSensor()
        ) {
            autoAsked = true
            showPermissionRationale()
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

    /** 一根柱：标签 + 该桶包含的日期 + 该桶总步数 */
    private data class Bucket(
        val label: String,
        val days: List<LocalDate>,
        val value: Int
    )


    private fun render() {
        if (_binding == null) return

        val days = windowDays()
        val inWindow = recent.filter { !it.date.isBefore(days.first()) && !it.date.isAfter(days.last()) }
        val totalSteps = inWindow.sumOf { it.steps }
        val distance = inWindow.sumOf { it.distanceKm.toDouble() }
        val kcal = inWindow.sumOf { it.kcal.toDouble() }

        // 日视图用圆环，周/月视图用柱状图（设计稿里周/月没有环，总量在底部三个数里）
        val showChart = range != Range.DAY
        binding.ringBlock.isVisible = !showChart
        binding.barChart.isVisible = showChart

        if (showChart) {
            binding.barChart.setBars(buckets(inWindow).map { it.label to it.value })
        } else {
            // 日视图：目标就是 goal，进度进环
            val target = goal.toFloat()
            binding.ring.setProgress(if (target <= 0f) 0f else totalSteps / target)
        }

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
        binding.tvRange.text = rangeLabel()

        binding.tvGoalRow.text = getString(R.string.steps_daily_goal_value, goal)
        binding.tvPermissionRow.text = when {
            hasPermission() -> getString(R.string.steps_permission_granted)   // 已开启
            permissionPermanentlyDenied -> getString(R.string.steps_permission_go_settings) // 去设置
            else -> getString(R.string.steps_permission_value)                // 去开启
        }

        // 明天以后没有数据，按钮置灰（点也没用，避免越翻越空）
        binding.btnNextDay.isEnabled = anchor.isBefore(LocalDate.now())
        binding.btnNextDay.alpha = if (binding.btnNextDay.isEnabled) 1f else 0.3f
    }

    /**
     * 把窗口内的日数据聚合成柱子。
     *
     * 日：1 根（anchor 当天，虽不用柱状图但保持一致）
     * 周：7 根，一天一根，标签用星期；最后一根若是今天显示「今日」
     * 月：按周分桶（1 号起每 7 天一刀，最后不足 7 天也留一根），标签用桶起始日
     */
    private fun buckets(inWindow: List<StepCount>): List<Bucket> {
        val byDate = inWindow.associateBy { it.date }
        fun valueOf(dates: List<LocalDate>): Int = dates.sumOf { byDate[it]?.steps ?: 0 }

        return when (range) {
            Range.DAY -> {
                val day = anchor.coerceAtMost(LocalDate.now())
                listOf(Bucket(WEEKDAY.format(day), listOf(day), valueOf(listOf(day))))
            }

            Range.WEEK -> weekDays().map { day ->
                Bucket(weekdayLabel(day), listOf(day), valueOf(listOf(day)))
            }

            Range.MONTH -> monthWeeks().map { week ->
                Bucket(MONTH_DAY_NUM.format(week.first()), week, valueOf(week))
            }
        }
    }

    /** 当前窗口包含的日期（升序），跨天算清楚才不会漏掉边界那天 */
    private fun windowDays(): List<LocalDate> = when (range) {
        Range.DAY -> listOf(anchor.coerceAtMost(LocalDate.now()))
        Range.WEEK -> weekDays()
        Range.MONTH -> monthDays()
    }

    /** 周视图：截止到 anchor 的 7 天（anchor 不超过今天） */
    private fun weekDays(): List<LocalDate> {
        val end = anchor.coerceAtMost(LocalDate.now())
        return (6 downTo 0).map { end.minusDays(it.toLong()) }
    }

    /** 月视图：anchor 所在自然月的全部日期 */
    private fun monthDays(): List<LocalDate> {
        val first = anchor.withDayOfMonth(1)
        return generateSequence(first) { it.plusDays(1) }
            .takeWhile { it.monthValue == first.monthValue && it.year == first.year }
            .toList()
    }

    /** 月视图的分桶：从 1 号开始每 7 天一组，最后一组可能不满 7 天 */
    private fun monthWeeks(): List<List<LocalDate>> {
        val days = monthDays()
        return days.chunked(WEEK_BUCKET_DAYS)
    }

    /** 周视图标签：今天显示「今日」，其余显示「周一/周二…」 */
    private fun weekdayLabel(date: LocalDate): String =
        if (date == LocalDate.now()) getString(R.string.steps_week_day_today)
        else WEEKDAY.format(date)

    private fun rangeLabel(): String = when (range) {
        Range.DAY -> MONTH_DAY.format(anchor.coerceAtMost(LocalDate.now()))
        Range.WEEK -> {
            val week = weekDays()
            "${MONTH_DAY.format(week.first())}-${MONTH_DAY.format(week.last())}"
        }

        Range.MONTH -> "${anchor.year}年${anchor.monthValue}月"
    }

    private fun shift(direction: Int) {
        val today = LocalDate.now()
        val next = when (range) {
            Range.DAY -> anchor.plusDays(direction.toLong())
            Range.WEEK -> anchor.plusWeeks(direction.toLong())
            Range.MONTH -> anchor.plusMonths(direction.toLong())
        }
        // 不允许翻到未来：翻过头就停在今天
        anchor = next.coerceAtMost(today)
        render()
    }


    private fun rangeLabel(start: LocalDate, end: LocalDate): String = when (range) {
        Range.DAY -> MONTH_DAY.format(end)
        Range.WEEK -> "${MONTH_DAY.format(start)}-${MONTH_DAY.format(end)}"
        Range.MONTH -> "${end.year}年${end.monthValue}月"
    }

    // ------------------------------------------------------------ 交互

    private fun showGoalSheet() {
        StepsGoalSheet.newInstance(goal).show(parentFragmentManager, StepsGoalSheet.TAG)
    }

    private fun showExplainDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.steps_explain_dialog_title)
            .setMessage(R.string.steps_explain_dialog_body)
            .setPositiveButton(R.string.steps_explain_value) { _, _ ->   // ← 只改这一行的字符串 id
                stepRepo.recalibrate()
                Toast.makeText(requireContext(), R.string.steps_recalibrated, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    private fun requestPermission() {
        // Android 10 以下不需要该权限
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            stepRepo.refresh()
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
        if(permissionPermanentlyDenied) showPermissionSettingsDialog() else showPermissionRationale()
    }

    /** 先解释再申请：系统弹窗只出现一次机会时，用户更可能点"允许" */
    /** 权限解释框：实心按钮、白字/红字 */
    private fun showPermissionRationale() {
        showPillDialog(
            title = getString(R.string.steps_permission_rationale_title),
            message = getString(R.string.steps_permission_rationale_body),
            confirmText = getString(R.string.steps_permission_allow),
            onConfirm = { permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
        )
    }

    /** 永久拒绝：只能引导去设置 */
    private fun showPermissionSettingsDialog() {
        showPillDialog(
            title = getString(R.string.steps_permission_settings_title),
            message = getString(R.string.steps_permission_settings_body),
            confirmText = getString(R.string.steps_permission_go_settings),
            onConfirm = { openAppSettings() },
        )
    }

    private fun showPillDialog(
        title: String,
        message: String,
        confirmText: String,
        onConfirm: () -> Unit,
    ) {
        val content = layoutInflater.inflate(R.layout.dialog_permission, null)
        content.findViewById<TextView>(R.id.tvDialogTitle).text = title
        content.findViewById<TextView>(R.id.tvDialogMessage).text = message
        val btnConfirm = content.findViewById<MaterialButton>(R.id.btnDialogConfirm)
        val btnCancel = content.findViewById<MaterialButton>(R.id.btnDialogCancel)
        btnConfirm.text = confirmText

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(content)
            .create()

        btnConfirm.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }
        btnCancel.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    /** 跳到本应用的系统设置页（唯一能重新打开"不再询问"权限的入口） */
    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().packageName, null)
            )
        )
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

        /** 一次取够 400 天：月视图可以往回翻 13 个月，翻页不用重新订阅 */
        const val RECENT_DAYS = 400

        /** 月视图每桶 7 天 */
        const val WEEK_BUCKET_DAYS = 7

        val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
        val MONTH_DAY_NUM: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d", Locale.CHINA)
        val WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.CHINA)
    }
}