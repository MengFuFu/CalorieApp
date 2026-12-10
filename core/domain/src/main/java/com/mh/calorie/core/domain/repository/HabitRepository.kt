package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.model.habit.HabitTemplate
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface HabitRepository {

    fun observeHabits(): Flow<List<Habit>>

    fun observeTemplates(): Flow<List<HabitTemplate>>

    /** 打卡 / 取消打卡（auto 型习惯忽略） */
    suspend fun toggle(habitId: Long, date: LocalDate = LocalDate.now())

    suspend fun add(template: HabitTemplate)

    /** App 打开时调用：把"每日打卡"当天补上 */
    suspend fun markAutoCheckIn(date: LocalDate = LocalDate.now())
}