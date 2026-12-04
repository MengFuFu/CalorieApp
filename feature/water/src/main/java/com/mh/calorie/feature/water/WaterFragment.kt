package com.mh.calorie.feature.water

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.mh.calorie.core.domain.repository.WaterRepository
import com.mh.calorie.core.model.WaterRecord
import com.mh.calorie.core.model.netOn
import com.mh.calorie.core.model.ofDate
import com.mh.calorie.feature.water.databinding.FragmentWaterBinding
import com.mh.calorie.feature.water.databinding.ItemWaterRecordBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * 喝水页。
 *
 * 数据流：WaterRepository（接口）→ observeAll() 的 Flow → allRecords 快照 → render()。
 * 页面自己不保存任何"事实"，只保存"当前看哪一天"这种界面状态。
 */
@AndroidEntryPoint
class WaterFragment : Fragment(R.layout.fragment_water) {

    private var _binding: FragmentWaterBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var repo: WaterRepository

    /** 当前查看的日期，默认今天 */
    private var selectedDate: LocalDate = LocalDate.now()

    /** 全部喝水记录的快照（由 Flow 推送更新） */
    private var allRecords: List<WaterRecord> = emptyList()

    /** 每日目标，由 Flow 推送更新 */
    private var goalMl: Int = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentWaterBinding.bind(view)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnSettings.setOnClickListener { comingSoon(R.string.water_settings) }
        binding.btnEditGoal.setOnClickListener { comingSoon(R.string.water_goal_edit) }
        binding.btnCustom.setOnClickListener { comingSoon(R.string.water_custom) }

        binding.btnCalendar.setOnClickListener {
            WaterCalendarSheet().show(childFragmentManager, WaterCalendarSheet.TAG)
        }

        // 日历选完日期 → 页面切到那天
        childFragmentManager.setFragmentResultListener(
            WaterCalendarSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val iso = bundle.getString(WaterCalendarSheet.RESULT_DATE) ?: return@setFragmentResultListener
            selectedDate = runCatching { LocalDate.parse(iso) }.getOrElse { LocalDate.now() }
            render()
        }

        binding.btnDrink.setOnClickListener {
            // 写操作是 suspend：交给 lifecycleScope，界面不做阻塞等待
            viewLifecycleOwner.lifecycleScope.launch {
                repo.add(LocalDateTime.of(selectedDate, LocalTime.now()), DEFAULT_CUP)
            }
        }

        // 数据一变，页面自己重画：两个来源（记录列表、目标值）合成一个界面
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    repo.observeAll().collect {
                        allRecords = it
                        render()
                    }
                }
                launch {
                    repo.observeGoalMl().collect {
                        goalMl = it
                        render()
                    }
                }
            }
        }
    }

    private fun render() {
        val dayRecords = allRecords.ofDate(selectedDate)
        val totalMl = dayRecords.sumOf { it.ml }
        val netMl = allRecords.netOn(selectedDate)
        val percent = if (goalMl > 0) (netMl * 100 / goalMl).coerceIn(0, 100) else 0

        binding.tvTitle.text = if (selectedDate == LocalDate.now()) {
            getString(R.string.water_title)
        } else {
            selectedDate.format(DATE_FORMAT)
        }
        binding.tvPercent.text = getString(R.string.water_percent_value, percent)
        binding.tvGoal.text = getString(R.string.water_goal_ml, goalMl)
        // 玻璃杯里的数字（binding.tvTodayMl 命中 97 行那个，224 行那个取不到）
        binding.tvTodayMl.text = getString(R.string.water_today_ml, totalMl)
        binding.pbWater.progress = percent
        binding.pbWater.post { moveMarker(percent) }
        // 新增：把百分比转成 0f~1f 的水位，杯子才会涨水 + 摇晃
        binding.waterGlass.setRatio(percent / 100f)

        renderRecords(dayRecords)
    }

    private fun renderRecords(dayRecords: List<WaterRecord>) {
        binding.containerRecords.removeAllViews()
        val empty = dayRecords.isEmpty()
        binding.tvEmpty.isVisible = empty
        binding.scrollRecords.isVisible = !empty
        binding.scrollRecords.scrollTo(0, 0)   // 换日期后回到顶部
        if (empty) return

        val inflater = LayoutInflater.from(requireContext())
        dayRecords.forEach { record ->
            val row = ItemWaterRecordBinding.inflate(inflater, binding.containerRecords, false)
            row.tvName.text = getString(R.string.water_record_name)
            row.tvTime.text = record.recordedAt.format(TIME_FORMAT)
            row.tvAmount.text = getString(R.string.water_amount_ml_compact, record.ml)
            row.tvDetail.text = getString(R.string.water_detail, record.ratio, record.ml)
            binding.containerRecords.addView(row.root)
        }
    }

    private fun moveMarker(percent: Int) {
        val track = binding.pbWater
        val marker = binding.ivMarker
        if (track.width == 0) {
            track.doOnLayout { moveMarker(percent) }
            return
        }
        val trackWidth = track.width
        val markerWidth = marker.width
        val head = trackWidth * percent / 100f
        marker.translationX = (head - markerWidth / 2f)
            .coerceIn(0f, (trackWidth - markerWidth).toFloat())
    }

    private fun comingSoon(titleRes: Int) {
        Toast.makeText(
            requireContext(),
            getString(R.string.toast_coming_soon, getString(titleRes), getString(R.string.water_module_name)),
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val DEFAULT_CUP = 200
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    }
}
