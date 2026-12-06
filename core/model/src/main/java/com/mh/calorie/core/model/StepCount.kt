package com.mh.calorie.core.model

import java.time.LocalDate

/**
 * 一天的步数汇总。
 *
 * 为什么不只存 steps：距离和消耗要按「当时的换算系数」算，
 * 以后换成 Health Connect 的真实距离时，界面层一行都不用改。
 */
data class StepCount(
    val date: LocalDate,
    val steps: Int,
    val distanceKm: Float,
    val kcal: Float
)

/**
 * 步数换算规则集中在这里。
 *
 * 0.7 米是成年人的平均步幅；0.04 kcal/步 是常用的粗估公式
 * （约等于 70kg 成人平地快走）。这两个值以后换成用户体重相关的算法时，
 * 只需要改这个对象。
 */
object StepMetrics {

    const val STRIDE_METER = 0.7f
    const val KCAL_PER_STEP = 0.04f

    fun distanceKm(steps: Int): Float = steps * STRIDE_METER / 1000f

    fun kcal(steps: Int): Float = steps * KCAL_PER_STEP

    fun of(date: LocalDate, steps: Int): StepCount =
        StepCount(date, steps, distanceKm(steps), kcal(steps))
}