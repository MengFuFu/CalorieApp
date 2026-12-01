package com.mh.calorie.core.data.food

import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.MealType
import com.mh.calorie.core.model.ofDate
import com.mh.calorie.core.model.ofMeal
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 内存实现的 FoodLogRepository（M4 接 Room 时只换这个类，UI 一行不改）。
 * 逻辑照抄原来的 TempFoodLogRepository，只加了三样：
 *  1. @Singleton —— 全 App 一份，多个屏共享同一份数据；
 *  2. Mutex —— 写操作是 suspend，两个协程同时 +1 时不会丢更新；
 *  3. Flow —— 读出口统一成 Flow，UI 订阅即可。
 */
@Singleton
class FoodLogRepositoryImpl @Inject constructor() : FoodLogRepository {

    private val mutex = Mutex()
    private val _logs = MutableStateFlow<List<FoodLog>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<FoodLog>> = _logs.asStateFlow()

    override fun observeByDate(date: LocalDate): Flow<List<FoodLog>> =
        _logs.map { it.ofDate(date) }.distinctUntilChanged()

    override fun observeByMeal(date: LocalDate, meal: MealType): Flow<List<FoodLog>> =
        _logs.map { it.ofMeal(date, meal) }.distinctUntilChanged()

    override suspend fun addOrIncrease(
        date: LocalDate,
        meal: MealType,
        name: String,
        baseQty: Float,
        unit: String,
        baseKcal: Float,
        carb: Float,
        protein: Float,
        fat: Float
    ): Long = mutex.withLock {
        val list = _logs.value
        val existing = list.firstOrNull { it.date == date && it.meal == meal && it.name == name }
        if (existing != null) {
            _logs.value = list.map { if (it.id == existing.id) it.copy(count = it.count + 1) else it }
            existing.id
        } else {
            val id = nextId++
            _logs.value = list + FoodLog(
                id = id,
                recordedAt = LocalDateTime.of(date, LocalTime.now()),
                meal = meal,
                name = name,
                baseQty = baseQty,
                unit = unit,
                baseKcal = baseKcal,
                baseCarb = carb,
                baseProtein = protein,
                baseFat = fat
            )
            id
        }
    }

    override suspend fun increase(id: Long) = mutex.withLock {
        _logs.value = _logs.value.map { if (it.id == id) it.copy(count = it.count + 1) else it }
    }

    override suspend fun decrease(id: Long) = mutex.withLock {
        _logs.value = _logs.value.mapNotNull {
            when {
                it.id != id -> it
                it.count <= 1 -> null      // 减到 0 整条删掉
                else -> it.copy(count = it.count - 1)
            }
        }
    }
}