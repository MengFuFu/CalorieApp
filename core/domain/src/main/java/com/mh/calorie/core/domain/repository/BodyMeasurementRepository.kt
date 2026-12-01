package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.BodyMeasurement
import com.mh.calorie.core.model.BodyPart
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/**
 * 围度记录。
 * 只有「读全部」和「写一条」两个能力；
 * 「每个部位最新值」「某部位近 N 天」这类派生计算在 core:model 的扩展函数里。
 */
interface BodyMeasurementRepository {

    /** 全部记录，按时间升序；同一天可以记多次 */
    fun observeAll(): Flow<List<BodyMeasurement>>

    /** 追加一条。同一分钟连记会顺延秒，保证顺序确定 */
    suspend fun add(recordedAt: LocalDateTime, part: BodyPart, valueCm: Float)
}