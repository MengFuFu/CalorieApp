package com.mh.calorie.core.data.steps

import com.mh.calorie.core.domain.repository.StepRepository
import com.mh.calorie.core.model.StepAvailability
import com.mh.calorie.core.model.StepCount
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.StepCountDto
import com.mh.calorie.core.network.StepDailyRequestDto
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteStepRepository @Inject constructor(
    private val sensor: SensorStepRepositoryImpl,
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : StepRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _goal = MutableStateFlow(DEFAULT_GOAL)
    private val _remoteHistory = MutableStateFlow<List<StepCount>?>(null)
    private var remoteGoalLoaded = false

    init {
        // 未登录时目标跟随传感器本地存储
        scope.launch {
            sensor.observeGoal().collect { goal ->
                if (!remoteGoalLoaded) _goal.value = goal
            }
        }
        // 登录态切换：登录拉远程历史+目标，退出回到传感器本地
        scope.launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    remoteGoalLoaded = false
                    _remoteHistory.value = null
                } else {
                    refreshRemote()
                    syncTodayToRemote()
                }
            }
        }
        // 传感器今天步数变化 → 防抖 1.5s 后写回后端
        scope.launch {
            sensor.observeToday().collectLatest { today ->
                delay(1500)
                if (!tokenStore.token().isNullOrBlank()) {
                    upsertToday(today)
                }
            }
        }
    }

    override fun observeToday(): Flow<StepCount> = sensor.observeToday()

    override fun observeRecent(days: Int): Flow<List<StepCount>> =
        combine(_remoteHistory, sensor.observeRecent(days)) { remote, local ->
            if (remote == null) {
                local
            } else {
                val from = LocalDate.now().minusDays((days - 1).coerceAtLeast(0).toLong())
                val merged = remote
                    .filter { !it.date.isBefore(from) }
                    .associateBy { it.date }
                    .toMutableMap()
                local.lastOrNull { it.date == LocalDate.now() }?.let {
                    merged[it.date] = it
                }
                merged.values.sortedBy { it.date }
            }
        }.distinctUntilChanged()

    override fun observeGoal(): Flow<Int> = _goal.asStateFlow()

    override fun observeAvailability(): Flow<StepAvailability> =
        sensor.observeAvailability()

    override suspend fun setGoal(steps: Int) {
        if (tokenStore.token().isNullOrBlank()) {
            val safe = steps.coerceIn(MIN_GOAL, MAX_GOAL)
            sensor.setGoal(safe)
            _goal.value = safe
            return
        }
        try {
            val saved = api.setStepsGoal(steps).requireData() ?: steps
            sensor.setGoal(saved)
            _goal.value = saved
            remoteGoalLoaded = true
        } catch (_: Exception) {
            sensor.setGoal(steps)
            _goal.value = steps.coerceIn(MIN_GOAL, MAX_GOAL)
        }
    }

    override fun refresh() = sensor.refresh()

    override fun recalibrate() {
        sensor.recalibrate()
        scope.launch {
            if (!tokenStore.token().isNullOrBlank()) {
                syncTodayToRemote()
            }
        }
    }

    override fun onDateRolledOver() {
        sensor.onDateRolledOver()
        scope.launch {
            if (!tokenStore.token().isNullOrBlank()) {
                refreshRemote()
            }
        }
    }

    override fun hasStepSensor(): Boolean = sensor.hasStepSensor()

    private suspend fun refreshRemote() {
        try {
            val list = api.stepsRecent(365)
                .requireData()
                .orEmpty()
                .mapNotNull { it.toModel() }
            _remoteHistory.value = list.sortedBy { it.date }
            val goal = api.stepsGoal().requireData()
            if (goal != null) {
                _goal.value = goal
                remoteGoalLoaded = true
            }
        } catch (_: Exception) {
            // 网络失败保留当前数据
        }
    }

    private suspend fun syncTodayToRemote() {
        try {
            if (sensor.observeAvailability().first() != StepAvailability.OK) return
            val today = sensor.observeToday().first()
            upsertToday(today)
            refreshRemote()
        } catch (_: Exception) {
            // 忽略，下次传感器回调/登录再同步
        }
    }

    private suspend fun upsertToday(today: StepCount) {
        try {
            api.upsertSteps(
                StepDailyRequestDto(
                    date = today.date.toString(),
                    steps = today.steps
                )
            ).requireData()
        } catch (_: Exception) {
            // 离线时忽略，等下次同步
        }
    }

    private fun StepCountDto.toModel(): StepCount? {
        val localDate = try {
            LocalDate.parse(date)
        } catch (_: Exception) {
            return null
        }
        return StepCount(
            date = localDate,
            steps = steps,
            distanceKm = distanceKm.toFloat(),
            kcal = kcal.toFloat()
        )
    }

    private companion object {
        const val DEFAULT_GOAL = 5000
        const val MIN_GOAL = 1000
        const val MAX_GOAL = 50000
    }
}