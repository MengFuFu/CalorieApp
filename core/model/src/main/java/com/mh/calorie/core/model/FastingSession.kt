package com.mh.calorie.core.model

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 一次断食会话。
 *
 * endedAt == null 表示「还没结束」：可能是计划中（startedAt 在未来），也可能是进行中。
 * cancelled 单独一个字段而不是用 endedAt 表达，因为「提前结束」和「取消计划」在统计上不同：
 *   - 提前结束：算一次记录，时长按实际算，但不算「成功」
 *   - 取消计划：整条丢掉，不进入统计
 */
data class FastingSession(
    val id: Long,
    val plan: FastingPlan,
    val startedAt: LocalDateTime,
    val endedAt: LocalDateTime? = null,
    val cancelled: Boolean = false
) {
    /** 按计划应该结束的时刻 */
    val plannedEndAt: LocalDateTime
        get() = startedAt.plusHours(plan.fastHours.toLong())

    /** 真正结束的时刻：已结束取 endedAt，否则取「现在」（调用方传进来，便于测试） */
    fun effectiveEndAt(now: LocalDateTime): LocalDateTime = endedAt ?: now

    /** 实际断食时长（分钟）。取消的返回 0，避免污染总时长 */
    fun actualMinutes(now: LocalDateTime): Long =
        if (cancelled) 0L
        else java.time.Duration.between(startedAt, effectiveEndAt(now)).toMinutes().coerceAtLeast(0L)

    /** 是否达成计划：结束时长度 >= 计划时长 */
    fun isSuccess(now: LocalDateTime): Boolean =
        !cancelled && !effectiveEndAt(now).isBefore(plannedEndAt)

    /** 这次断食覆盖到的所有日期（跨天断食会占两个格子） */
    val dates: List<LocalDate>
        get() = listOf(startedAt.toLocalDate(), (endedAt ?: plannedEndAt).toLocalDate())
            .distinct()
}