package com.mh.calorie.feature.record.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mh.calorie.core.domain.repository.BodyMeasurementRepository
import com.mh.calorie.core.model.BodyMeasurement
import com.mh.calorie.core.model.BodyPart
import com.mh.calorie.core.model.latestByPart
import com.mh.calorie.core.model.seriesOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class BodyViewModel @Inject constructor(
    private val repo: BodyMeasurementRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BodyUiState())
    val uiState: StateFlow<BodyUiState> = _uiState.asStateFlow()

    /** 记录快照：Flow 更新它，网格和折线都从这里算 */
    private var records: List<BodyMeasurement> = emptyList()

    init {
        viewModelScope.launch {
            repo.observeAll().collect { list ->
                records = list
                render()
            }
        }
    }

    fun selectPart(part: BodyPart) {
        _uiState.update { it.copy(selectedPart = part) }
        renderChart()
    }

    fun setRange(days: Int) {
        _uiState.update { it.copy(rangeDays = days) }
        renderChart()
    }

    /** 面板一次提交多项；没填的部位不会出现在 Map 里 */
    fun save(entries: Map<BodyPart, Float>, at: LocalDateTime) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            entries.forEach { (part, valueCm) -> repo.add(at, part, valueCm) }
            // 不在这里改状态：写完 Flow 会回来，render() 自然重绘
        }
    }

    /** 六个部位的最新值铺进网格 */
    private fun render() {
        val latest = records.latestByPart()
        _uiState.update { state ->
            state.copy(rows = BodyPart.entries.map { part -> BodyPartRow(part, latest[part]) })
        }
        renderChart()
    }

    /** 按当前「部位 + 区间」重算折线点，x 轴标签用 M/d */
    private fun renderChart() {
        val state = _uiState.value
        val points = records.seriesOf(state.selectedPart, state.rangeDays)
            .map { BodyChartPoint(it.date, it.date.format(CHART_LABEL), it.valueCm) }
        _uiState.update { it.copy(chartPoints = points) }
    }

    private companion object {
        val CHART_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")
    }
}