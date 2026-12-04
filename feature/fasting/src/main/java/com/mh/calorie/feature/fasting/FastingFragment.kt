package com.mh.calorie.feature.fasting

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.mh.calorie.core.designsystem.R as DsR
import com.mh.calorie.core.domain.repository.FastingRepository
import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.core.model.FastingSession
import com.mh.calorie.core.model.summaryIn
import com.mh.calorie.core.ui.dialog.InfoDialogFragment
import com.mh.calorie.feature.fasting.databinding.FragmentFastingBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * 记录断食页。
 *
 * 四种状态全部从「当前会话 + 当前时间」推出来，不额外存状态字段，
 * 这样不存在「页面显示断食中、数据里已经结束」的不一致：
 *
 *   NONE    —— 没有未结束的会话          → 暂无计划 + 00:00:00
 *   WAITING —— startedAt 在未来          → 未到断食时间（不显示倒计时）
 *   RUNNING —— startedAt <= now < 计划结束 → 断食中 + 已断时长
 *   DONE    —— now >= 计划结束            → 断食完成 + 计划时长
 */
@AndroidEntryPoint
class FastingFragment : Fragment(R.layout.fragment_fasting) {

    @Inject
    lateinit var repo: FastingRepository

    private var _binding: FragmentFastingBinding? = null
    private val binding get() = _binding!!

    /** 数据快照：仓库发射什么就存什么，渲染只读这份，避免边遍历边变 */
    private var sessions: List<FastingSession> = emptyList()

    /** 统计窗口右端（含当天）。设计稿是「最近 7 天」，不是自然周 */
    private var windowEnd: LocalDate = LocalDate.now()

    /** 到点自动结束的一次性开关：end() 会再触发一次 collect，没有它会反复进入 */
    private var autoEnding = false

    private lateinit var historyAdapter: FastingRecordAdapter

    private enum class ScreenState { NONE, WAITING, RUNNING, DONE }

    private val clockFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFastingBinding.bind(view)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnHelp.setOnClickListener {
            binding.btnHelp.setOnClickListener {
                InfoDialogFragment.newInstance(
                    getString(R.string.fasting_help_title),
                    getString(R.string.fasting_help_body)
                ).show(parentFragmentManager, InfoDialogFragment.TAG)
            }
        }

        binding.btnAction.setOnClickListener { onActionClick() }
        // 开始时间那一行（文字 + 铅笔）整行可点，比只点 18dp 的小图标好点得多
        binding.rowStart.setOnClickListener { onEditStartClick() }

        binding.btnPrevWeek.setOnClickListener { shiftWindow(-7) }
        binding.btnNextWeek.setOnClickListener { shiftWindow(7) }

        historyAdapter = FastingRecordAdapter { session -> confirmDelete(session) }
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = historyAdapter

        // ---------- 计划弹窗回调 ----------
        setFragmentResultListener(FastingPlanSheet.REQUEST_KEY) { _, bundle ->
            val name = bundle.getString(FastingPlanSheet.RESULT_PLAN)
                ?: return@setFragmentResultListener
            val plan = runCatching { FastingPlan.valueOf(name) }.getOrNull()
                ?: return@setFragmentResultListener
            viewLifecycleOwner.lifecycleScope.launch {
                // 选完方案立即从现在开始；想改起点再点铅笔
                repo.start(plan, LocalDateTime.now())
            }
        }

        // ---------- 开始时间滚轮回调 ----------
        setFragmentResultListener(FastingTimeSheet.REQUEST_KEY) { _, bundle ->
            val raw = bundle.getString(FastingTimeSheet.RESULT_DATETIME)
                ?: return@setFragmentResultListener
            val picked = runCatching { LocalDateTime.parse(raw, FastingTimeSheet.FORMATTER) }
                .getOrNull() ?: return@setFragmentResultListener
            val plan = currentSession()?.plan ?: return@setFragmentResultListener
            viewLifecycleOwner.lifecycleScope.launch {
                // start() 内部会把旧会话收尾，所以这里不用先 end()
                repo.start(plan, picked)
            }
        }

        // ---------- 订阅数据 ----------
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repo.observeAll().collect { snapshot ->
                    sessions = snapshot
                    render()
                    autoEndIfDue()
                }
            }
        }

        // ---------- 秒表 ----------
        // 只重绘「时间相关」的部分（倒计时 + 进度弧），不动列表与统计，
        // 否则每秒重建一遍整页，滚动位置和按钮 ripple 都会被打断
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    renderClock()
                    delay(1_000L)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // ---------------------------------------------------------------- 状态推导

    /** 「当前会话」= 未取消且未结束的那条；仓库保证最多一条 */
    private fun currentSession(): FastingSession? =
        sessions.firstOrNull { !it.cancelled && it.endedAt == null }

    private fun resolveState(current: FastingSession?): ScreenState {
        if (current == null) return ScreenState.NONE
        val now = LocalDateTime.now()
        return when {
            now.isBefore(current.startedAt) -> ScreenState.WAITING
            now.isBefore(current.plannedEndAt) -> ScreenState.RUNNING
            else -> ScreenState.DONE
        }
    }

    /**
     * 计划到点后补一次结束。
     * 用 plannedEndAt 而不是 now：用户可能是隔夜才打开 App，
     * 按 now 记就会得到一条“12 小时 40 分”的假记录；按计划边界记才如实。
     */
    private fun autoEndIfDue() {
        if(autoEnding) return
        val current = currentSession() ?: return
        if(resolveState(current) != ScreenState.DONE) return
        autoEnding = true
        viewLifecycleOwner.lifecycleScope.launch {
            repo.end(current.plannedEndAt)
            autoEnding = false
        }
    }

    // ---------------------------------------------------------------- 渲染

    private fun render() {
        val current = currentSession()
        val state = resolveState(current)

        applyTheme(running = state == ScreenState.RUNNING)

        // 左上角计划胶囊：没计划时整块不占位
        binding.tvPlanBadge.visibility = if (current != null) View.VISIBLE else View.GONE
        binding.tvPlanBadge.text = current?.plan?.label.orEmpty()

        binding.tvState.text = getString(
            when (state) {
                ScreenState.NONE -> R.string.fasting_state_none
                ScreenState.WAITING -> R.string.fasting_state_waiting
                ScreenState.RUNNING -> R.string.fasting_state_running
                ScreenState.DONE -> R.string.fasting_state_done
            }
        )
        // 「未到断食时间」在设计稿里是单独一行大字，且不显示 00:00:00
        binding.tvState.textSize = if (state == ScreenState.WAITING) 22f else 14f
        binding.tvCountdown.visibility =
            if (state == ScreenState.WAITING) View.GONE else View.VISIBLE

        binding.btnAction.text = getString(
            when (state) {
                ScreenState.NONE, ScreenState.DONE -> R.string.fasting_action_choose_plan
                ScreenState.WAITING -> R.string.fasting_action_start_early
                ScreenState.RUNNING -> R.string.fasting_action_end_early
            }
        )

        if (current == null) {
            binding.tvStartTime.text = getString(R.string.fasting_time_empty)
            binding.tvEndTime.text = getString(R.string.fasting_time_empty)
        } else {
            binding.tvStartTime.text = formatClock(current.startedAt)
            binding.tvEndTime.text = formatClock(current.plannedEndAt)
        }

        renderClock()
        renderStats()
        renderHistory()
    }

    /** 每秒调用：只改倒计时文本和弧长 */
    private fun renderClock() {
        if (_binding == null) return
        val current = currentSession()
        val state = resolveState(current)
        val now = LocalDateTime.now()

        val progress = when (state) {
            ScreenState.RUNNING -> {
                val total = Duration.between(current!!.startedAt, current.plannedEndAt).seconds
                val elapsed = Duration.between(current.startedAt, now).seconds
                if (total <= 0L) 0f else (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }

            ScreenState.DONE -> 1f
            else -> 0f
        }
        binding.ring.setProgress(progress)

        binding.tvCountdown.text = when (state) {
            ScreenState.NONE -> getString(R.string.fasting_countdown_zero)
            // 这一行此时是 GONE，写占位值只是为了避免复用旧文本
            ScreenState.WAITING -> getString(R.string.fasting_countdown_zero)
            ScreenState.RUNNING -> formatClockSpan(Duration.between(current!!.startedAt, now))
            // 完成态显示「计划时长」而不是一直在涨的实时值
            ScreenState.DONE -> formatClockSpan(
                Duration.between(current!!.startedAt, current.plannedEndAt)
            )
        }
    }

    private fun renderStats() {
        val summary = sessions.summaryIn(windowEnd)

        // 没有记录时设计稿显示两个横杠，而不是 0
        binding.tvSuccessCount.text = if (summary.hasAnyRecord) {
            summary.successCount.toString()
        } else getString(R.string.fasting_stats_empty)

        binding.tvFastingDays.text = if (summary.hasAnyRecord) {
            summary.fastingDays.toString()
        } else getString(R.string.fasting_stats_empty)

        binding.tvTotalDuration.text = if (summary.totalMinutes > 0L) {
            formatDuration(summary.totalMinutes)
        } else getString(R.string.fasting_stats_empty)

        binding.tvLongest.text = summary.longestMinutes
            ?.takeIf { it > 0L }
            ?.let { formatDuration(it) }
            ?: getString(R.string.fasting_stats_empty)

        val start = windowEnd.minusDays(6)
        binding.tvRange.text = getString(
            R.string.fasting_range,
            getString(R.string.fasting_month_day, start.monthValue, start.dayOfMonth),
            getString(R.string.fasting_month_day, windowEnd.monthValue, windowEnd.dayOfMonth)
        )
    }

    /** 列表与统计卡共用同一个窗口（windowEnd 往前 7 天），翻周箭头两边一起变 */
    private fun renderHistory() {
        val at = LocalDateTime.now()
        val start = windowEnd.minusDays(6)

        // 与会话的「时间区间」比较，跨天断食只要有一天落在窗口内就算
        val inWindow = sessions
            .filter { !it.cancelled }
            .filter { session ->
                val s = session.startedAt.toLocalDate()
                val e = session.effectiveEndAt(at).toLocalDate()
                !e.isBefore(start) && !s.isAfter(windowEnd)
            }
            .sortedByDescending { it.startedAt }

        // 分组：同一天只有第一条带日期头
        val rows = mutableListOf<FastingRecordAdapter.Row>()
        var lastHeader: LocalDate? = null
        inWindow.forEach { session ->
            val day = session.startedAt.toLocalDate()
            rows += FastingRecordAdapter.Row(
                headerDate = if (day == lastHeader) null else day,
                session = session
            )
            lastHeader = day
        }

        historyAdapter.submit(rows)
        binding.tvHistoryEmpty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        binding.tvHistoryFooter.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun confirmDelete(session: FastingSession) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.fasting_record_title)
            .setMessage(getString(R.string.fasting_record_plan_summary, session.plan.label))
            .setNegativeButton(R.string.fasting_record_delete) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.remove(session.id)
                    Toast.makeText(
                        requireContext(),
                        R.string.fasting_record_deleted,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    /** 换主题：整页背景、圆环、按钮、角色 tint 一起切，少一个就会「半红半绿」 */
    private fun applyTheme(running: Boolean) {
        val context = requireContext()
        val accent = ContextCompat.getColor(
            context,
            if (running) R.color.fasting_coral else R.color.fasting_green
        )
        binding.rootFasting.setBackgroundResource(
            if (running) R.drawable.bg_fasting_page_coral else R.drawable.bg_fasting_page_green
        )
        binding.ring.setRingColors(
            accent,
            ContextCompat.getColor(
                context,
                if (running) R.color.fasting_ring_track_coral else R.color.fasting_ring_track_green
            )
        )
        binding.tvState.setTextColor(
            if (running) ContextCompat.getColor(context, R.color.fasting_coral_text)
            else ContextCompat.getColor(context, DsR.color.text_secondary)
        )
        binding.btnAction.backgroundTintList = ColorStateList.valueOf(accent)
    }

    // ---------------------------------------------------------------- 交互

    private fun onActionClick() {
        val current = currentSession()
        when (resolveState(current)) {
            ScreenState.NONE, ScreenState.DONE -> showPlanSheet()

            ScreenState.WAITING -> current?.let { session ->
                // 「提前开始」= 把起点设为现在（start 内部会关闭旧会话）
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.start(session.plan, LocalDateTime.now())
                }
            }

            ScreenState.RUNNING -> viewLifecycleOwner.lifecycleScope.launch {
                repo.end(LocalDateTime.now())
            }
        }
    }

    private fun onEditStartClick() {
        val current = currentSession()
        if (current == null) {
            // 还没选方案时点铅笔，直接给方案列表，少一次无效操作
            showPlanSheet()
            return
        }
        FastingTimeSheet.newInstance(current.startedAt)
            .show(parentFragmentManager, FastingTimeSheet.TAG)
    }

    private fun showPlanSheet() {
        FastingPlanSheet().show(parentFragmentManager, FastingPlanSheet.TAG)
    }

    private fun shiftWindow(days: Int) {
        val next = windowEnd.plusDays(days.toLong())
        // 不允许翻到未来（未来不会有记录，翻过去只是空白）
        windowEnd = if (next.isAfter(LocalDate.now())) LocalDate.now() else next
        renderStats()
        renderHistory()
    }

    // ---------------------------------------------------------------- 格式化

    /** 今天 15:34 / 明天 04:34 / 12月5日 04:34 */
    private fun formatClock(time: LocalDateTime): String {
        val today = LocalDate.now()
        val hm = time.format(clockFormatter)
        return when {
            time.toLocalDate() == today -> getString(R.string.fasting_time_today, hm)
            time.toLocalDate() == today.plusDays(1) -> getString(R.string.fasting_time_tomorrow, hm)
            else -> getString(R.string.fasting_time_date, time.monthValue, time.dayOfMonth, hm)
        }
    }

    /** 00:00:06 这种；超过 99 小时也不截断（一天内不会出现，但多留一手） */
    private fun formatClockSpan(duration: Duration): String {
        val total = duration.seconds.coerceAtLeast(0L)
        return String.format(
            Locale.US,
            "%02d:%02d:%02d",
            total / 3600,
            (total % 3600) / 60,
            total % 60
        )
    }

    /** 3小时20分 / 45分 */
    private fun formatDuration(minutes: Long): String {
        val hours = minutes / 60
        val mins = minutes % 60
        return if (hours <= 0L) {
            getString(R.string.fasting_duration_min, mins)
        } else {
            getString(R.string.fasting_duration_hm, hours, mins)
        }
    }
}