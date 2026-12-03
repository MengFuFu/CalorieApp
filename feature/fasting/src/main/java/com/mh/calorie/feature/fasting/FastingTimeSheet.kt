package com.mh.calorie.feature.fasting

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.mh.calorie.feature.fasting.databinding.SheetFastingTimeBinding
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 选择断食开始时间。
 *
 * 不复用 core:ui 的 DateWheelSheet，因为那一个写死了「最近 90 天且不能选未来」——
 * 断食是允许把开始时间设在今天晚些时候、甚至明天的（预约）。
 * 这里是「前 7 天 ~ 后 3 天」，覆盖「补记」和「预约」两种真实用法。
 */
class FastingTimeSheet : BottomSheetDialogFragment() {

    private var _binding: SheetFastingTimeBinding? = null
    private val binding get() = _binding!!

    /** 候选日期，索引与滚轮位置一一对应 */
    private val days = mutableListOf<LocalDate>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetFastingTimeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val initial = arguments?.getString(ARG_DATETIME)
            ?.let { runCatching { LocalDateTime.parse(it, FORMATTER) }.getOrNull() }
            ?: LocalDateTime.now()

        buildDays(initial.toLocalDate())

        binding.wheelDay.setItems(days.map { dayLabel(it) }, days.indexOf(initial.toLocalDate()).coerceAtLeast(0))
        binding.wheelHour.setItems((0..23).map { getString(R.string.fasting_hour_format, it) }, initial.hour)
        binding.wheelMinute.setItems((0..59).map { getString(R.string.fasting_minute_format, it) }, initial.minute)

        binding.btnClose.setOnClickListener { dismiss() }
        binding.btnConfirm.setOnClickListener { confirm() }
    }

    override fun onStart() {
        super.onStart()
        // 换掉 Material 自带的直角白底，和别的时间面板一致
        dialog?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.apply {
            setBackgroundResource(R.drawable.bg_sheet_white)
            layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** 前 7 天（补记历史）到后 3 天（预约） */
    private fun buildDays(selected: LocalDate) {
        val today = LocalDate.now()
        days.clear()
        for (offset in -7..3) {
            days += today.plusDays(offset.toLong())
        }
        // 传入的日期万一不在窗口里（比如上次选的很久以前），单独补到最前面，避免索引错位
        if (selected !in days) days.add(0, selected)
    }

    private fun dayLabel(day: LocalDate): String {
        val today = LocalDate.now()
        return when (day) {
            today -> getString(R.string.fasting_day_today)
            today.plusDays(1) -> getString(R.string.fasting_day_tomorrow)
            today.plusDays(2) -> getString(R.string.fasting_day_after_tomorrow)
            else -> day.format(DAY_FORMATTER)
        }
    }

    private fun confirm() {
        val date = days.getOrNull(binding.wheelDay.selectedIndex) ?: return
        // 时、分滚轮的下标就是数值本身，不用再查表
        val time = LocalTime.of(binding.wheelHour.selectedIndex, binding.wheelMinute.selectedIndex)

        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(RESULT_DATETIME to date.atTime(time).format(FORMATTER))
        )
        dismiss()
    }

    companion object {
        const val TAG = "FastingTimeSheet"
        const val REQUEST_KEY = "fasting_time_request"
        const val RESULT_DATETIME = "fasting_time_value"

        /** 与宿主约定的传输格式：字符串比 Serializable 稳，跨进程也不会炸 */
        val FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

        private const val ARG_DATETIME = "arg_datetime"
        private val DAY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)

        fun newInstance(current: LocalDateTime): FastingTimeSheet = FastingTimeSheet().apply {
            arguments = bundleOf(ARG_DATETIME to current.format(FORMATTER))
        }
    }
}