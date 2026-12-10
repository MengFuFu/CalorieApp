package com.mh.calorie.core.model.habit

import java.time.LocalDate

/** 添加习惯页的五个分组 */
enum class HabitCategory { DIET, SPORT, WATER, SLEEP, OTHER }

/**
 * 一个已添加的习惯。
 * dates 只存"打过卡的日期"，不存布尔矩阵 —— 判断某天是否打卡就是 contains，连续天数由它推。
 */
data class Habit(
    val id: Long,
    val name: String,
    val category: HabitCategory,
    val dates: List<LocalDate> = emptyList(),
    /** "每日打卡"这种跟随 App 使用自动完成的，不允许手动取消 */
    val auto: Boolean = false
) {
    fun checkedOn(date: LocalDate): Boolean = dates.contains(date)

    /**
     * 连续打卡天数。
     * 今天还没打时从昨天往前数：晚上 8 点打开 App 不该显示"连续 0 天"。
     */
    fun streak(today: LocalDate): Int {
        var cursor = if(checkedOn(today)) today else today.minusDays(1)
        var count = 0
        while (checkedOn(cursor)) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }
}

/** 可添加的习惯模板（还没添加的那些） */
data class HabitTemplate(val name: String, val category: HabitCategory)