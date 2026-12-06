package com.mh.calorie.core.data.steps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.mh.calorie.core.domain.repository.StepRepository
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

/**
 * 用手机自带的计步传感器实现步数仓储。
 *
 * 三个必须知道的点：
 *  1. TYPE_STEP_COUNTER 返回的是「开机以来的累计值」，不是今天的步数。
 *     所以要在 SharedPreferences 里存一个基线（baseline），今天步数 = 累计值 - 基线。
 *  2. 基线必须和日期一起存。跨天（或跨重启）时累计值不会归零，
 *     但「今天」应该从 0 开始，所以日期变了就重置基线。
 *  3. Android 10（API 29）起读计步要 ACTIVITY_RECOGNITION 权限，
 *     没授权就注册不上传感器 —— 此时先给 0，等界面上授权成功再 refresh()。
 *
 * 目前进程活着才会计步（没有前台服务），和项目里其他内存实现的口径一致；
 * 接 Room + 前台服务时，把 publishToday() 里的落库补上即可。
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

    /** 历史上每天的步数（升序），今天的条目由传感器回调实时改写 */
    private val _history = MutableStateFlow(seedHistory())

    init {
        registerIfPossible()
    }

    override fun observeToday(): Flow<StepCount> =
        _today.map { StepMetrics.of(LocalDate.now(), it) }

    override fun observeRecent(days: Int): Flow<List<StepCount>> =
        _history.map { list ->
            val from = LocalDate.now().minusDays((days - 1).coerceAtLeast(0).toLong())
            list.filter { !it.date.isBefore(from) }
        }

    override fun observeGoal(): Flow<Int> = _goal.asStateFlow()

    override suspend fun setGoal(steps: Int) {
        val safe = steps.coerceIn(MIN_GOAL, MAX_GOAL)
        _goal.value = safe
        prefs.edit().putInt(KEY_GOAL, safe).apply()
    }

    override fun hasStepSensor(): Boolean = stepSensor != null

    override fun refresh() {
        sensorManager?.unregisterListener(this)
        registerIfPossible()
    }

    // ------------------------------------------------------------ 传感器

    private fun registerIfPossible() {
        val sensor = stepSensor ?: return
        if (needsPermission() && !permissionGranted()) return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val total = event.values[0]
        val today = LocalDate.now()
        val savedDate = LocalDate.ofEpochDay(prefs.getLong(KEY_BASE_DATE, today.toEpochDay()))

        // 首次使用、跨天、或基线丢失：就地把当前累计值当基线，今天从 0 起
        if (savedDate != today || !prefs.contains(KEY_BASELINE)) {
            prefs.edit()
                .putFloat(KEY_BASELINE, total)
                .putLong(KEY_BASE_DATE, today.toEpochDay())
                .apply()
            publishToday(0)
            return
        }

        val baseline = prefs.getFloat(KEY_BASELINE, total)
        publishToday((total - baseline).toInt().coerceAtLeast(0))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // ------------------------------------------------------------ 内存态

    private fun publishToday(steps: Int) {
        if (_today.value == steps) return
        _today.value = steps
        val today = LocalDate.now()
        val todays = StepMetrics.of(today, steps)
        _history.value = _history.value
            .filterNot { it.date == today } + todays
    }

    /**
     * 演示数据：前 6 天给点历史，周/月视图才有东西可看。
     * 真机上这些数据以后由 Room 提供；先保留是为了让统计不是一片 0。
     */
    private fun seedHistory(): List<StepCount> {
        val today = LocalDate.now()
        val demo = listOf(4210, 5860, 3120, 7880, 4550, 6900)
        val past = demo.mapIndexed { index, steps ->
            StepMetrics.of(today.minusDays((demo.size - index).toLong()), steps)
        }
        return past + StepMetrics.of(today, 0)
    }

    private fun needsPermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private fun permissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

    private companion object {
        const val PREFS_NAME = "step_prefs"
        const val KEY_BASELINE = "baseline"
        const val KEY_BASE_DATE = "baseline_date"
        const val KEY_GOAL = "goal"

        const val DEFAULT_GOAL = 5000
        const val MIN_GOAL = 1000
        const val MAX_GOAL = 50000
    }
}