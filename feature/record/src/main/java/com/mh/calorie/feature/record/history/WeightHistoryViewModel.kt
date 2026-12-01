package com.mh.calorie.feature.record.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.core.model.WeightRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class WeightHistoryViewModel @Inject constructor(
    private val repo: WeightRecordRepository,
    private val profileRepo: UserProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeightHistoryUiState())
    val uiState: StateFlow<WeightHistoryUiState> = _uiState.asStateFlow()

    /** 当前看的月份，默认本月 */
    private var month: YearMonth = YearMonth.now()

    /** 两个数据源各留一份快照，翻月时不用重新订阅 */
    private var records: List<WeightRecord> = emptyList()
    private var profile: UserProfile = UserProfile()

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

    fun previousMonth() {
        month = month.minusMonths(1)
        refresh()
    }

    fun nextMonth() {
        if (month >= YearMonth.now()) return
        month = month.plusMonths(1)
        refresh()
    }

    /** 无参：数据从 records / profile 两个快照里取 */
    private fun refresh() {
        val groups = records
            .filter { YearMonth.from(it.date) == month }
            .groupBy { it.date }
            .toSortedMap(reverseOrder())
            .map { (date, sameDay) ->
                WeightDayGroup(
                    dateText = date.format(DAY_FORMAT),
                    rows = sameDay.sortedByDescending { it.recordedAt }.map {
                        WeightHistoryRow(
                            time = it.recordedAt.format(TIME_FORMAT),
                            weightKg = it.weightKg,
                            // 体脂率现在属于用户档案，不随单条记录走
                            bodyFatPercent = profile.bodyFatPercent
                        )
                    }
                )
            }

        _uiState.value = WeightHistoryUiState(
            monthText = month.format(MONTH_FORMAT),
            groups = groups,
            isEmpty = groups.isEmpty(),
            canGoNext = month < YearMonth.now()
        )
    }

    private companion object {
        val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA)
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
        val MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)
    }
}