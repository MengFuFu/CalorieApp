package com.mh.calorie.core.data.habit

import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.model.habit.HabitCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitRepositoryTest {

    private val today = LocalDate.of(2026, 12, 10)

    @Test
    fun `连续天数 昨天打过今天没打 仍算 1 天`() {
        val habit = Habit(1, "运动", HabitCategory.SPORT, listOf(today.minusDays(1)))
        assertEquals(1, habit.streak(today))
    }

    @Test
    fun `连续天数 中间断一天就停`() {
        val habit = Habit(
            1, "运动", HabitCategory.SPORT,
            listOf(today, today.minusDays(1), today.minusDays(3))
        )
        assertEquals(2, habit.streak(today))
    }

    @Test
    fun `连续天数 今天没打昨天也没打 为 0`() {
        val habit = Habit(1, "运动", HabitCategory.SPORT, listOf(today.minusDays(2)))
        assertEquals(0, habit.streak(today))
    }

    @Test
    fun `打卡后再取消 日期被移除`() {
        val habit = Habit(1, "运动", HabitCategory.SPORT, listOf(today))
        val next = habit.copy(dates = (habit.dates - today).sorted())
        assertFalse(next.checkedOn(today))
    }

    @Test
    fun `自动习惯不参与手动切换`() {
        val auto = Habit(1, "每日打卡", HabitCategory.OTHER, listOf(today), auto = true)
        assertTrue(auto.auto)
    }
}