package com.mh.calorie.core.model

import java.time.LocalDateTime

/**
 * 围度列表的派生计算。
 * 和 FoodLogQueries 一样：UI、UseCase、单测都能直接用，不需要仓库再开方法。
 */

/** 每个部位最新一次的值；没记录过的部位不出现在 Map 里 */
fun List<BodyMeasurement>.latestByPart(): Map<BodyPart, Float> =
    groupBy { it.part }
        .mapValues { (_, samePart) -> samePart.maxByOrNull { it.recordedAt }!!.valueCm }

/** 某部位最近 [days] 天的记录，按时间升序（画折线用） */
fun List<BodyMeasurement>.seriesOf(
    part: BodyPart,
    days: Int,
    now: LocalDateTime = LocalDateTime.now()
): List<BodyMeasurement> {
    val from = now.minusDays(days.toLong())
    return filter { it.part == part && !it.recordedAt.isBefore(from) }
        .sortedBy { it.recordedAt }
}