package com.mh.calorie.core.data.sport

import com.mh.calorie.core.domain.repository.CustomSportRepository
import com.mh.calorie.core.model.CustomSport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** [CustomSportRepository] 的内存实现。 */
@Singleton
class CustomSportRepositoryImpl @Inject constructor() : CustomSportRepository {

    private val mutex = Mutex()

    private val _items = MutableStateFlow<List<CustomSport>>(emptyList())

    private val items: StateFlow<List<CustomSport>> = _items.asStateFlow()

    override fun observeAll(): Flow<List<CustomSport>> = items

    override suspend fun add(sport: CustomSport) {
        mutex.withLock {
            _items.value = _items.value.filterNot { it.name == sport.name } + sport
        }
    }
}