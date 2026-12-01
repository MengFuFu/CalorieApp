package com.mh.calorie.core.data.food

import com.mh.calorie.core.domain.repository.CustomFoodRepository
import com.mh.calorie.core.model.CustomFood
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** 内存实现：M4 接 Room 时只换这个类 */
@Singleton
class CustomFoodRepositoryImpl @Inject constructor() : CustomFoodRepository {

    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<CustomFood>>(emptyList())

    override fun observeAll(): Flow<List<CustomFood>> = _items.asStateFlow()

    override suspend fun add(food: CustomFood) = mutex.withLock {
        _items.update { list -> list.filterNot { it.name == food.name } + food }
    }

    override suspend fun toggleFavorite(name: String) = mutex.withLock {
        _items.update { list ->
            list.map { if(it.name == name) it.copy(favorite = !it.favorite) else it }
        }
    }

    override suspend fun byName(name: String): CustomFood?  =
        _items.value.firstOrNull { it.name == name }
}