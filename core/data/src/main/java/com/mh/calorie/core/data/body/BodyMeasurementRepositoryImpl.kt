package com.mh.calorie.core.data.body

import com.mh.calorie.core.domain.repository.BodyMeasurementRepository
import com.mh.calorie.core.model.BodyMeasurement
import com.mh.calorie.core.model.BodyPart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BodyMeasurementRepositoryImpl @Inject constructor() : BodyMeasurementRepository {

    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<BodyMeasurement>>(demoRecords())

    override fun observeAll(): Flow<List<BodyMeasurement>> = _records.asStateFlow()

    override suspend fun add(recordedAt: LocalDateTime, part: BodyPart, valueCm: Float) =
        mutex.withLock {
            _records.update { list ->
                // 面板只能选到「分」，同一分钟连记会得到完全相同的 recordedAt；
                // 「最新一次」用 maxByOrNull 取，并列时返回最早那条 → 必须顺延秒。
                var at = recordedAt
                while (list.any { it.recordedAt == at }) at = at.plusSeconds(1)
                (list + BodyMeasurement(at, part, valueCm)).sortedBy { it.recordedAt }
            }
        }

    /** 演示数据：每个部位 5 个点（-28/-21/-14/-7/0 天）。M4 接 Room 后整段删掉 */
    private fun demoRecords(): List<BodyMeasurement> {
        val today = LocalDateTime.now().withHour(8).withMinute(0).withSecond(0).withNano(0)
        return BodyPart.entries.flatMapIndexed { index, part ->
            SEED_DAYS.mapIndexed { i, dayOffset ->
                BodyMeasurement(
                    today.plusDays(dayOffset.toLong()),
                    part,
                    SEED_VALUES[index] + SEED_DELTAS[i]
                )
            }
        }
    }

    private companion object {
        val SEED_VALUES = floatArrayOf(20f, 30f, 20f, 40f, 10f, 15f)
        /** 越早的点略大一点，折线才有「在变细」的走势 */
        val SEED_DELTAS = floatArrayOf(1.5f, 1.0f, 0.5f, 0.2f, 0f)
        val SEED_DAYS = intArrayOf(-28, -21, -14, -7, 0)
    }
}