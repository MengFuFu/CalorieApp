package com.mh.calorie.core.data.steps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.mh.calorie.core.domain.repository.StepRepository
import com.mh.calorie.core.model.StepAvailability
import com.mh.calorie.core.model.StepCount
import com.mh.calorie.core.model.StepMetrics
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * 用手机自带的计步传感器实现步数仓储。
 *
 * 关键事实：TYPE_STEP_COUNTER 给的是「开机以来的累计值」，
 * 所以“今天走了多少”永远是「现在的累计值 − 今天 0 点的累计值」。
 * 难点全在“怎么拿到今天 0 点的累计值”：
 *  - 零点那一刻 App 几乎不可能在前台，回调不会发生；
 *  - 手机重启后累计值会归零；
 *  - 传感器重校准也可能让累计值跳变。
 * 所以这里存的是「上一次采样」，再由 StepBaselineCalculator 推出今天的基线。
 */
@Singleton
class SensorStepRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : StepRepository, SensorEventListener {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val stepSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    /** 今天走过的步数 */
    private val _today = MutableStateFlow(0)

    private val _goal = MutableStateFlow(prefs.getInt(KEY_GOAL, DEFAULT_GOAL))

    /** 数据源可用性，初值直接算一次，界面一订阅就能看到「没传感器 / 没权限」 */
    private val _availability = MutableStateFlow(checkAvailability())

    /** 历史上每天的步数（升序），今天的条目由采样实时改写 */
    private val _history = MutableStateFlow(seedHistory())

    private var registered = false

    init {
        migrateLegacyPrefs()
        // 先用磁盘上的上次采样算出今天的数，别等第一次回调——
        // 用户不动手机时，回调可能几分钟才来一次。
        publishStoredToday()
        registerIfPossible()
    }

    override fun observeToday(): Flow<StepCount> =
        _today
            // 订阅时补注册：权限可能是 App 启动之后才授予的，init 那次注册会落空
            .onStart { refresh() }
            .map { StepMetrics.of(LocalDate.now(), it) }

    override fun observeRecent(days: Int): Flow<List<StepCount>> =
        _history.map { list ->
            val from = LocalDate.now().minusDays((days - 1).coerceAtLeast(0).toLong())
            list.filter { !it.date.isBefore(from) }
        }

    override fun observeGoal(): Flow<Int> = _goal.asStateFlow()

    override fun observeAvailability(): Flow<StepAvailability> = _availability.asStateFlow()

    override suspend fun setGoal(steps: Int) {
        val safe = steps.coerceIn(MIN_GOAL, MAX_GOAL)
        _goal.value = safe
        prefs.edit().putInt(KEY_GOAL, safe).apply()
    }

    override fun hasStepSensor(): Boolean = stepSensor != null

    override fun refresh() {
        sensorManager?.unregisterListener(this)
        registered = false
        registerIfPossible()
    }

    /**
     * 把此刻已知的累计值直接当成今天的基线，今天步数归零。
     * 注意用的是 last_total（上一次采样）而不是"现在真实值"：
     * 我们手里只有上次采样，用它做基线意味着"上次采样那一刻算今天起点"，
     * 误差 = 上次采样到现在这几分钟 —— 比继续显示错乱的数字可接受。
     */
    override fun recalibrate() {
        val lastTotal = readState().lastTotal
        if (lastTotal == null) {
            // 从没采过样，没东西可校准，只能重注册等第一次回调
            refresh()
            return
        }

        val today = LocalDate.now().toEpochDay()
        prefs.edit()
            .putLong(KEY_BASE_DAY, today)
            .putFloat(KEY_BASE_TOTAL, lastTotal)
            .apply()

        publishToday(0) // 立刻让界面归零，不等下一次回调
        refresh()
    }

    /**
     * 跨天时把"今天的展示值"清零。
     *
     * 只动内存与历史里的今天这一条，不动 last_total / base_total：
     *  - base_total 还是昨天的，第一次回调会走"跨天"分支，用 last_total 重设；
     *  - 现在清屏只是避免用户看到"今天的日期 + 昨天的步数"。
     */
    override fun onDateRolledOver() {
        val today = LocalDate.now().toEpochDay()
        val baseDay = readState().baseDay

        // 基线已经是今天 = 已经有回调处理过了，不用重复清
        if (baseDay == null || baseDay == today) return

        publishToday(0)
    }

    // ------------------------------------------------------------ 传感器

    private fun registerIfPossible() {
        if (registered) return
        // 每次注册前重算：用户可能刚在系统设置里开了权限
        _availability.value = checkAvailability()

        val sensor = stepSensor ?: return
        if (needsPermission() && !permissionGranted()) return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        val ok = sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI) ?: false
        registered = ok
        Log.d(TAG, "register ok=$ok availability=${_availability.value} sensor=$sensor")
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return

        val total = event.values[0]
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()

        val result = StepBaselineCalculator.compute(readState(), total, today)

        // 一次写入四个量：顺序无关，都是同步 commit 语义的 apply
        prefs.edit()
            .putFloat(KEY_LAST_TOTAL, total)
            .putLong(KEY_LAST_TS, nowMillis)
            .putLong(KEY_BASE_DAY, result.baseDay)
            .putFloat(KEY_BASE_TOTAL, result.baseTotal)
            .apply()

        Log.d(TAG, "onSensorChanged total=$total steps=${result.steps}")
        publishToday(result.steps)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // ------------------------------------------------------------ 磁盘状态

    /** 读磁盘上的三个量；缺任何一个都当成“没采过样” */
    private fun readState(): StepBaselineCalculator.State =
        StepBaselineCalculator.State(
            lastTotal = if (prefs.contains(KEY_LAST_TOTAL)) prefs.getFloat(KEY_LAST_TOTAL, 0f) else null,
            baseDay = if (prefs.contains(KEY_BASE_DAY)) prefs.getLong(KEY_BASE_DAY, 0L) else null,
            baseTotal = if (prefs.contains(KEY_BASE_TOTAL)) prefs.getFloat(KEY_BASE_TOTAL, 0f) else null
        )

    /**
     * 冷启动时先用上次采样估一个今天的数：
     *  - 基线还是今天的 → 直接 last_total − base_total；
     *  - 已经跨天 → 显示 0，等第一次回调再用“上次采样”当基线。
     */
    private fun publishStoredToday() {
        val today = LocalDate.now().toEpochDay()
        val state = readState()
        val baseDay = state.baseDay ?: return
        val baseTotal = state.baseTotal ?: return
        val lastTotal = state.lastTotal ?: return

        val steps = if (baseDay == today) {
            (lastTotal - baseTotal).toInt().coerceAtLeast(0)
        } else {
            0
        }
        publishToday(steps)
    }

    /**
     * 老版本存的是 baseline / baseline_date（没有 last_total），
     * 升级后直接弃用：宁可今天从 0 重新起算，也不能拿错基线算出天文数字。
     */
    private fun migrateLegacyPrefs() {
        if (!prefs.contains(KEY_LEGACY_BASELINE)) return
        prefs.edit()
            .remove(KEY_LEGACY_BASELINE)
            .remove(KEY_LEGACY_BASE_DATE)
            .apply()
    }

    // ------------------------------------------------------------ 可用性

    /**
     * 判定顺序：先看硬件有没有传感器，再看权限。
     * 没传感器的话，权限给不给都读不到。
     */
    private fun checkAvailability(): StepAvailability = when {
        stepSensor == null -> StepAvailability.NO_SENSOR
        needsPermission() && !permissionGranted() -> StepAvailability.PERMISSION_REQUIRED
        else -> StepAvailability.OK
    }

    // ------------------------------------------------------------ 内存态

    private fun publishToday(steps: Int) {
        val today = LocalDate.now()
        if(_today.value != steps) _today.value = steps

        // 历史里今天那条必须跟 _today 一致：否则详情页显示种子值、首页显示 0
        if(_history.value.firstOrNull { it.date == today }?.steps != steps) {
            _history.value = _history.value.filterNot { it.date == today } +
                    StepMetrics.of(today, steps)
        }
    }

    /** 演示数据：只造过去 59 天，绝不造今天——今天的数必须来自真实传感器 */
    private fun seedHistory(): List<StepCount> {
        val today = LocalDate.now()
        val list = mutableListOf<StepCount>()
        for (dayOffset in 59 downTo 1) { // 59..1，不含 0
            val date = today.minusDays(dayOffset.toLong())
            val step = (1000..9000).random()
            list.add(StepMetrics.of(date, step))
        }
        return list
    }

    private fun needsPermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private fun permissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

    private companion object {
        const val PREFS_NAME = "step_prefs"
        const val KEY_GOAL = "goal"

        // 新算法：上次采样 + 当天基线
        const val KEY_LAST_TOTAL = "last_total"
        const val KEY_LAST_TS = "last_ts"
        const val KEY_BASE_DAY = "base_day"
        const val KEY_BASE_TOTAL = "base_total"

        // 老版本的键，只用于升级时清理
        const val KEY_LEGACY_BASELINE = "baseline"
        const val KEY_LEGACY_BASE_DATE = "baseline_date"

        const val TAG = "StepSensor"
        const val DEFAULT_GOAL = 5000
        const val MIN_GOAL = 1000
        const val MAX_GOAL = 50000
    }
}