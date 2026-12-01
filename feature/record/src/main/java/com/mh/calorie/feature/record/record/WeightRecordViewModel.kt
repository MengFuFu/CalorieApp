package com.mh.calorie.feature.record.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mh.calorie.core.domain.bmi.BmiCalculator
import com.mh.calorie.core.domain.bmi.WeightProgressCalculator
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.core.model.WeightRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class WeightRecordViewModel @Inject constructor(
    private val repo: WeightRecordRepository,
    private val profileRepo: UserProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeightUiState())
    val uiState: StateFlow<WeightUiState> = _uiState.asStateFlow()

    /** 两个数据源各留一份快照，refresh 时合并成 WeightUiState */
    private var records: List<WeightRecord> = emptyList()
    private var profile: UserProfile = UserProfile()
    private var rangeDays: Int = DEFAULT_RANGE_DAYS

    init {
        viewModelScope.launch {
            repo.observeAll().collect { list ->
                records = list
                refresh()
            }
        }
        viewModelScope.launch {
            profileRepo.observe().collect { snapshot ->
                profile = snapshot
                refresh()
            }
        }
    }

    /** 近一月 / 近一周切换 */
    fun selectRange(days: Int) {
        rangeDays = days
        refresh()
    }

    /** 记录体重。at 由输入面板的日期滚轮决定，不传就是今天 */
    fun addWeight(weightKg: Float, at: LocalDateTime = LocalDateTime.now()) {
        viewModelScope.launch { repo.add(at, weightKg) }
    }

    /** 改初始体重：进度基准变了，整页重算 */
    fun setStartWeight(kg: Float) {
        viewModelScope.launch { profileRepo.setStartWeight(kg) }
    }

    /** 改目标体重：进度终点和「增重/减重」文案一起变 */
    fun setTargetWeight(kg: Float) {
        viewModelScope.launch { profileRepo.setTargetWeight(kg) }
    }

    private fun refresh() {
        // 同一天记了多次时，图表只取当天最后一次
        val daily = records.groupBy { it.date }
            .mapValues { (_, sameDay) -> sameDay.maxByOrNull { it.recordedAt }!! }
            .toSortedMap()

        val current = daily.values.lastOrNull()?.weightKg ?: profile.startWeightKg
        val bmi = BmiCalculator.bmi(current, profile.heightCm)
        val from = LocalDate.now().minusDays(rangeDays.toLong() - 1)

        val points = daily.values.filter { it.date >= from }.map {
            WeightChartPoint(label = it.date.format(MD_FORMAT), date = it.date, weightKg = it.weightKg)
        }

        _uiState.value = WeightUiState(
            currentWeightKg = current,
            startWeightKg = profile.startWeightKg,
            targetWeightKg = profile.targetWeightKg,
            heightCm = profile.heightCm,
            bmi = bmi,
            bmiCategory = BmiCalculator.category(bmi),
            bodyFatPercent = profile.bodyFatPercent,
            changedKg = WeightProgressCalculator.changedKg(profile.startWeightKg, current),
            progressPercent = WeightProgressCalculator.progressPercent(
                profile.startWeightKg, current, profile.targetWeightKg
            ),
            isGainGoal = profile.targetWeightKg > profile.startWeightKg,
            chartPoints = points,
            lastRecordDate = daily.keys.lastOrNull(),
            // 输入面板按 "yyyy-MM-dd" 查历史值，所以 key 要转成字符串
            weightByDate = daily.entries.associate { it.key.toString() to it.value.weightKg },
            rangeDays = rangeDays
        )
    }

    private companion object {
        const val DEFAULT_RANGE_DAYS = 30
        val MD_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d", Locale.CHINA)
    }
}