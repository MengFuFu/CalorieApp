package com.mh.calorie.core.model

import java.time.LocalDate

/**
 * 断食统计卡要的 4 个数字。做成一个值对象，UI 只负责显示。
 * 默认值都给 null / 0，UI 遇到 null 显示 "--"（设计稿里没数据就是两个横杠）。
 */
data class FastingSummary(
    /** 达成的次数；窗口内没有任何成功记录就是 0 */
    val successCount: Int = 0,
    /** 有断食记录的天数（跨天只算 1 天） */
    val fastingDays: Int = 0,
    /** 总时长（分钟） */
    val totalMinutes: Long = 0L,
    /** 单次最长（分钟），没有记录是 null → 显示 "--" */
    val longestMinutes: Long? = null,
    /** 窗口内是否有任何记录，用来决定第一个格子显示 0 还是 "--" */
    val hasAnyRecord: Boolean = false
)

/**
 * 统计窗口：从 end 往前数 days 天（含 end 当天）。
 * 设计稿「11月27日-12月3日」= end=12/3、days=7，所以是「最近 7 天」而不是自然周。
 */
fun List<FastingSession>.summaryIn(end: LocalDate, days: Int = 7, now: java.time.LocalDateTime? = null): FastingSummary {
    val start = end.minusDays((days - 1).toLong())
    val at = now ?: java.time.LocalDateTime.now()

    // 先按窗口过滤：只要与窗口有交集就算进来
    val inWindow = filter { session ->
        val s = session.startedAt.toLocalDate()
        val e = session.effectiveEndAt(at).toLocalDate()
        !e.isBefore(start) && !s.isAfter(end)
    }.filter { !it.cancelled }

    if (inWindow.isEmpty()) return FastingSummary()

    val successCount = inWindow.count { it.isSuccess(at) }
    val fastingDays = inWindow.flatMap { it.dates }
        .filter { !it.isBefore(start) && !it.isAfter(end) }
        .distinct()
        .size
    val totalMinutes = inWindow.sumOf { it.actualMinutes(at) }
    val longest = inWindow.maxOfOrNull { it.actualMinutes(at) }

    return FastingSummary(
        successCount = successCount,
        fastingDays = fastingDays,
        totalMinutes = totalMinutes,
        longestMinutes = longest,
        hasAnyRecord = true
    )
}