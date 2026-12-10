package com.mh.calorie.core.data.habit

import com.mh.calorie.core.domain.repository.HabitRepository
import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.model.habit.HabitCategory
import com.mh.calorie.core.model.habit.HabitTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemoryHabitRepositoryImpl @Inject constructor() : HabitRepository {

    private val mutex = Mutex()
    private var nextId = 100L

    private val _habits = MutableStateFlow(seedHabits())
    private val _templates = MutableStateFlow(HabitCatalog.templates)

    override fun observeHabits(): Flow<List<Habit>> = _habits.asStateFlow()

    override fun observeTemplates(): Flow<List<HabitTemplate>> = _templates.asStateFlow()

    override suspend fun toggle(habitId: Long, date: LocalDate) = mutex.withLock {
        _habits.value = _habits.value.map { habit ->
            // 自动型习惯不接受手动操作，直接原样返回
            if(habit.id != habitId || habit.auto) return@map habit
            // 如果这天已经打了，就删掉这个日期；没打就加上，最后排好序
            val next = if(habit.checkedOn(date)) habit.dates - date else habit.dates + date
            habit.copy(dates = next.sorted())
        }
    }

    override suspend fun add(template: HabitTemplate) = mutex.withLock {
        // 同名视为同一个习惯，重复点"添加"不会产生两条
        if(_habits.value.any { it.name == template.name }) return@withLock
        _habits.value = _habits.value + Habit(nextId++, template.name, template.category)
    }

    // 遍历所有 auto 习惯，如果当天还没打卡，自动加上日期
    override suspend fun markAutoCheckIn(date: LocalDate) = mutex.withLock {
        _habits.value = _habits.value.map { habit ->
            if(habit.auto && !habit.checkedOn(date)) habit.copy(dates = habit.dates + date) else habit
        }
    }

    /** 演示数据：两条今天已打、四条未打，和设计图一致 */
    private fun seedHabits(): List<Habit> {
        val today = LocalDate.now()
        return listOf(
            Habit(1, "每日打卡", HabitCategory.OTHER, listOf(today), auto = true),
            Habit(2, "吃早饭", HabitCategory.DIET, listOf(today)),
            Habit(3, "吃水果", HabitCategory.DIET, listOf(today)),
            Habit(4, "运动", HabitCategory.SPORT),
            Habit(5, "多喝水", HabitCategory.WATER),
            Habit(6, "早睡", HabitCategory.SLEEP),
            Habit(7, "便便", HabitCategory.OTHER),
        )
    }
}

/** 添加页候选清单 */
internal object HabitCatalog {
    val templates: List<HabitTemplate> = listOf(
        HabitTemplate("吃早饭", HabitCategory.DIET),
        HabitTemplate("不吃碳酸饮料", HabitCategory.DIET),
        HabitTemplate("吃水果", HabitCategory.DIET),
        HabitTemplate("不吃夜宵", HabitCategory.DIET),
        HabitTemplate("不吃垃圾食品", HabitCategory.DIET),
        HabitTemplate("不暴食", HabitCategory.DIET),
        HabitTemplate("七分饱", HabitCategory.DIET),
        HabitTemplate("少油少盐", HabitCategory.DIET),
        HabitTemplate("细嚼慢咽", HabitCategory.DIET),
        HabitTemplate("早餐", HabitCategory.DIET),
        HabitTemplate("午餐", HabitCategory.DIET),
        HabitTemplate("晚餐", HabitCategory.DIET),
        HabitTemplate("运动", HabitCategory.SPORT),
        HabitTemplate("跑步", HabitCategory.SPORT),
        HabitTemplate("瑜伽", HabitCategory.SPORT),
        HabitTemplate("Plank 平板支撑", HabitCategory.SPORT),
        HabitTemplate("去健身房", HabitCategory.SPORT),
        HabitTemplate("睡前拉伸", HabitCategory.SPORT),
        HabitTemplate("俯卧撑", HabitCategory.SPORT),
        HabitTemplate("有氧运动", HabitCategory.SPORT),
        HabitTemplate("无氧运动", HabitCategory.SPORT),
        HabitTemplate("多喝水", HabitCategory.WATER),
        HabitTemplate("早起一杯水", HabitCategory.WATER),
        HabitTemplate("每天八杯水", HabitCategory.WATER),
        HabitTemplate("早睡", HabitCategory.SLEEP),
        HabitTemplate("早起", HabitCategory.SLEEP),
        HabitTemplate("睡午觉", HabitCategory.SLEEP),
        HabitTemplate("便便", HabitCategory.OTHER),
        HabitTemplate("看书", HabitCategory.OTHER),
        HabitTemplate("背单词", HabitCategory.OTHER),
        HabitTemplate("睡前刷牙", HabitCategory.OTHER),
        HabitTemplate("不抽烟", HabitCategory.OTHER),
        HabitTemplate("不发脾气", HabitCategory.OTHER),
        HabitTemplate("不跷二郎腿", HabitCategory.OTHER),
        HabitTemplate("不驼背", HabitCategory.OTHER),
        HabitTemplate("不久坐", HabitCategory.OTHER),
        HabitTemplate("睡前泡脚", HabitCategory.OTHER),
        HabitTemplate("冥想", HabitCategory.OTHER),
    )
}