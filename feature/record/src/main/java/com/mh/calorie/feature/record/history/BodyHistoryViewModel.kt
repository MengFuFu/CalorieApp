package com.mh.calorie.feature.record.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mh.calorie.core.domain.repository.BodyMeasurementRepository
import com.mh.calorie.core.model.BodyMeasurement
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
class BodyHistoryViewModel @Inject constructor(
    private val repo: BodyMeasurementRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BodyHistoryUiState())
    val uiState: StateFlow<BodyHistoryUiState> = _uiState.asStateFlow()

    private var month: YearMonth = YearMonth.now()

    /** 记录快照，翻月时不用重新订阅 */
    private var records: List<BodyMeasurement> = emptyList()

    init {
        viewModelScope.launch {
            repo.observeAll().collect { list ->
                records = list
                refresh()
            }
        }
    }

    fun previousMonth() {
        month = month.minusMonths(1)
        refresh()
    }

    fun nextMonth() {
        // 到当前月就停，避免翻到「未来的空月份」
        if (month >= YearMonth.now()) return
        month = month.plusMonths(1)
        refresh()
    }

    private fun refresh() {
        val groups = records
            .filter { YearMonth.from(it.date) == month }
            .groupBy { it.date }
            .toSortedMap(reverseOrder()) // 日期倒序：今天在最上面
            .map { (date, sameDay) ->
                BodyDayGroup(
                    dateText = date.format(DAY_FORMAT),
                    rows = sameDay.sortedByDescending { it.recordedAt }.map {
                        BodyHistoryRow(
                            time = it.recordedAt.format(TIME_FORMAT),
                            part = it.part,
                            valueCm = it.valueCm
                        )
                    }
                )
            }

        _uiState.value = BodyHistoryUiState(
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