package com.mh.calorie.core.model

import java.time.LocalDate

/**
 * 喝水的派生计算。
 *
 * 这些函数之所以放在 model 而不是仓储里：
 * 仓储只负责"存/取"，而"某天喝了多少、水位多少"是纯函数计算结果，
 * 放这里可以被 UI、测试、以后的统计模块共用，且不需要任何依赖注入。
 */

/** 某天的喝水记录，时间倒序（最新的在最上面） */
fun List<WaterRecord>.ofDate(date: LocalDate): List<WaterRecord> =
    filter { it.date == date }.sortedByDescending { it.recordedAt }

/** 某天的净水量合计（含水量的加权，例如茶按 80% 算） */
fun List<WaterRecord>.netOn(date: LocalDate): Int =
    filter { it.date == date }.sumOf { it.netMl }

/**
 * 水位 0f..1f：当天净水量 ÷ 每日目标。
 * 目标为 0 时返回 0，避免除零；超过目标截断到 1。
 */
fun List<WaterRecord>.ratioOn(date: LocalDate, goalMl: Int): Float {
    if (goalMl <= 0) return 0f
    return (netOn(date).toFloat() / goalMl).coerceIn(0f, 1f)
}
