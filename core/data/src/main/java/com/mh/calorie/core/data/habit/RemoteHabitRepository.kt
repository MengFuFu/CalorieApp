package com.mh.calorie.core.data.habit

import com.mh.calorie.core.domain.repository.HabitRepository
import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.model.habit.HabitCategory
import com.mh.calorie.core.model.habit.HabitTemplate
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.HabitDto
import com.mh.calorie.core.network.HabitTemplateDto
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteHabitRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : HabitRepository {

    private val mutex = Mutex()
    private val _habits = MutableStateFlow<List<Habit>>(emptyList())
    private val _templates = MutableStateFlow(HabitCatalog.templates)
    private var nextLocalId = 100L

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock { _habits.value = emptyList() }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeHabits(): Flow<List<Habit>> = _habits.asStateFlow()

    override fun observeTemplates(): Flow<List<HabitTemplate>> = _templates.asStateFlow()

    override suspend fun toggle(habitId: Long, date: LocalDate) {
        if (tokenStore.token().isNullOrBlank()) {
            toggleLocal(habitId, date)
            return
        }
        try {
            api.toggleHabit(habitId, date.toString()).requireData()
            toggleLocal(habitId, date)
        } catch (_: Exception) {
            toggleLocal(habitId, date)
        }
    }

    override suspend fun add(template: HabitTemplate) {
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(template)
            return
        }
        try {
            val dto = api.addHabit(
                HabitTemplateDto(
                    name = template.name,
                    category = template.category.name
                )
            ).requireData()
            val model = dto?.toModel()
            if (model != null) {
                mutex.withLock {
                    if (_habits.value.none { it.name == model.name }) {
                        _habits.value = _habits.value + model
                    }
                }
            } else {
                addLocal(template)
            }
        } catch (_: Exception) {
            addLocal(template)
        }
    }

    override suspend fun markAutoCheckIn(date: LocalDate) {
        if (tokenStore.token().isNullOrBlank()) {
            markAutoCheckInLocal(date)
            return
        }
        try {
            api.autoCheckIn(date.toString()).requireData()
            markAutoCheckInLocal(date)
        } catch (_: Exception) {
            markAutoCheckInLocal(date)
        }
    }

    private suspend fun refresh() {
        try {
            val habits = api.habits()
                .requireData()
                .orEmpty()
                .mapNotNull { it.toModel() }
            val templates = api.habitTemplates()
                .requireData()
                .orEmpty()
                .mapNotNull { it.toModel() }
            mutex.withLock {
                _habits.value = habits
                if (templates.isNotEmpty()) _templates.value = templates
            }
        } catch (_: Exception) {
            // 网络失败保留当前列表
        }
    }

    private suspend fun toggleLocal(habitId: Long, date: LocalDate) {
        mutex.withLock {
            _habits.value = _habits.value.map { habit ->
                if (habit.id != habitId || habit.auto) return@map habit
                val next = if (habit.checkedOn(date)) habit.dates - date else habit.dates + date
                habit.copy(dates = next.sorted())
            }
        }
    }

    private suspend fun addLocal(template: HabitTemplate) {
        mutex.withLock {
            if (_habits.value.any { it.name == template.name }) return@withLock
            _habits.value = _habits.value + Habit(
                id = nextLocalId++,
                name = template.name,
                category = template.category
            )
        }
    }

    private suspend fun markAutoCheckInLocal(date: LocalDate) {
        mutex.withLock {
            _habits.value = _habits.value.map { habit ->
                if (habit.auto && !habit.checkedOn(date)) {
                    habit.copy(dates = (habit.dates + date).sorted())
                } else {
                    habit
                }
            }
        }
    }

    private fun HabitDto.toModel(): Habit? {
        val categoryValue = HabitCategory.entries.firstOrNull { it.name == category } ?: return null
        val parsedDates = dates.mapNotNull { text ->
            try {
                LocalDate.parse(text)
            } catch (_: Exception) {
                null
            }
        }
        return Habit(
            id = id,
            name = name,
            category = categoryValue,
            dates = parsedDates.sorted(),
            auto = auto
        )
    }

    private fun HabitTemplateDto.toModel(): HabitTemplate? {
        val categoryValue = HabitCategory.entries.firstOrNull { it.name == category } ?: return null
        return HabitTemplate(name = name, category = categoryValue)
    }
}