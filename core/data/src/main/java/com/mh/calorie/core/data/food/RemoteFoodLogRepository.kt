package com.mh.calorie.core.data.food

import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.MealType
import com.mh.calorie.core.model.ofDate
import com.mh.calorie.core.model.ofMeal
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.FoodLogAddRequestDto
import com.mh.calorie.core.network.FoodLogDto
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteFoodLogRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : FoodLogRepository {

    private val mutex = Mutex()
    private val _logs = MutableStateFlow<List<FoodLog>>(emptyList())
    private var nextLocalId = 1L

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock { _logs.value = emptyList() }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<FoodLog>> = _logs.asStateFlow()

    override fun observeByDate(date: LocalDate): Flow<List<FoodLog>> =
        _logs.map { it.ofDate(date) }.distinctUntilChanged()

    override fun observeByMeal(date: LocalDate, meal: MealType): Flow<List<FoodLog>> =
        _logs.map { it.ofMeal(date, meal) }.distinctUntilChanged()

    // 新增或者累加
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
    ): Long {
        if (tokenStore.token().isNullOrBlank()) {
            return addLocalOrIncrease(date, meal, name, baseQty, unit, baseKcal, carb, protein, fat)
        }
        try {
            val dto = api.addOrIncreaseFood(
                FoodLogAddRequestDto(
                    recordedAt = LocalDateTime.of(date, LocalTime.now()).format(API_FORMAT),
                    meal = meal.name,
                    name = name,
                    baseQty = baseQty.toDouble(),
                    unit = unit,
                    baseKcal = baseKcal.toDouble(),
                    baseCarb = carb.toDouble(),
                    baseProtein = protein.toDouble(),
                    baseFat = fat.toDouble()
                )
            ).requireData()
            val model = dto?.toModel() ?: return addLocalOrIncrease(
                date, meal, name, baseQty, unit, baseKcal, carb, protein, fat
            )
            mutex.withLock {
                _logs.value = _logs.value
                    .filterNot { it.id == model.id }
                    .plus(model)
                    .sortedBy { it.recordedAt }
            }
            return model.id
        } catch (_: Exception) {
            return addLocalOrIncrease(date, meal, name, baseQty, unit, baseKcal, carb, protein, fat)
        }
    }

    override suspend fun increase(id: Long) {
        if (tokenStore.token().isNullOrBlank()) {
            updateLocalCount(id, +1)
            return
        }
        try {
            val dto = api.increaseFood(id).requireData()
            val model = dto?.toModel()
            if (model != null) updateOrAdd(model) else updateLocalCount(id, +1)
        } catch (_: Exception) {
            updateLocalCount(id, +1)
        }
    }

    override suspend fun decrease(id: Long) {
        if (tokenStore.token().isNullOrBlank()) {
            removeOrDecreaseLocal(id)
            return
        }
        try {
            val dto = api.decreaseFood(id).requireData()
            val model = dto?.toModel()
            if (model != null) updateOrAdd(model) else removeLocal(id)
        } catch (_: Exception) {
            removeOrDecreaseLocal(id)
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.foodLogs(null)
                .requireData()
                .orEmpty()
                .mapNotNull { it.toModel() }
            mutex.withLock {
                _logs.value = list.sortedBy { it.recordedAt }
            }
        } catch (_: Exception) {
            // 网络失败保留当前列表
        }
    }

    private suspend fun updateOrAdd(model: FoodLog) {
        mutex.withLock {
            _logs.value = _logs.value
                .filterNot { it.id == model.id }
                .plus(model)
                .sortedBy { it.recordedAt }
        }
    }

    private suspend fun addLocalOrIncrease(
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
            _logs.value = list.map {
                if (it.id == existing.id) it.copy(count = it.count + 1) else it
            }
            existing.id
        } else {
            val id = nextLocalId++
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

    private suspend fun updateLocalCount(id: Long, delta: Int) {
        mutex.withLock {
            _logs.value = _logs.value.map {
                if (it.id == id) it.copy(count = (it.count + delta).coerceAtLeast(1)) else it
            }
        }
    }

    private suspend fun removeOrDecreaseLocal(id: Long) {
        mutex.withLock {
            _logs.value = _logs.value.mapNotNull {
                when {
                    it.id != id -> it
                    it.count <= 1 -> null
                    else -> it.copy(count = it.count - 1)
                }
            }
        }
    }

    private suspend fun removeLocal(id: Long) {
        mutex.withLock {
            _logs.value = _logs.value.filterNot { it.id == id }
        }
    }

    private fun FoodLogDto.toModel(): FoodLog? {
        val logId = id ?: return null
        val mealType = MealType.entries.firstOrNull { it.name == meal } ?: return null
        val time = try {
            LocalDateTime.parse(recordedAt, API_FORMAT)
        } catch (_: Exception) {
            return null
        }
        return FoodLog(
            id = logId,
            recordedAt = time,
            meal = mealType,
            name = name,
            baseQty = baseQty.toFloat(),
            unit = unit,
            baseKcal = baseKcal.toFloat(),
            baseCarb = baseCarb.toFloat(),
            baseProtein = baseProtein.toFloat(),
            baseFat = baseFat.toFloat(),
            count = count
        )
    }

    private companion object {
        val API_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}