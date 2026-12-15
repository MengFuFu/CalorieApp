package com.mh.calorie.core.data.sport

import com.mh.calorie.core.domain.repository.CustomSportRepository
import com.mh.calorie.core.model.CustomSport
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.CustomSportDto
import com.mh.calorie.core.network.CustomSportRequestDto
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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteCustomSportRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : CustomSportRepository {

    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<CustomSport>>(emptyList())

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock { _items.value = emptyList() }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<CustomSport>> = _items.asStateFlow()

    override suspend fun add(sport: CustomSport) {
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(sport)
            return
        }
        try {
            val dto = api.addCustomSport(
                CustomSportRequestDto(
                    name = sport.name,
                    minutes = sport.minutes,
                    kcal = sport.kcal.toDouble(),
                    photoUri = sport.photoUri
                )
            ).requireData()
            val model = dto?.toModel() ?: sport
            mutex.withLock {
                _items.value = _items.value.filterNot { it.name == model.name } + model
            }
        } catch (_: Exception) {
            addLocal(sport)
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.customSports()
                .requireData()
                .orEmpty()
                .map { it.toModel() }
            mutex.withLock {
                _items.value = list
            }
        } catch (_: Exception) {
            // 网络失败保留当前列表，不覆盖成空
        }
    }

    private suspend fun addLocal(sport: CustomSport) {
        mutex.withLock {
            _items.value = _items.value.filterNot { it.name == sport.name } + sport
        }
    }

    private fun CustomSportDto.toModel(): CustomSport = CustomSport(
        name = name,
        minutes = minutes,
        kcal = kcal.toFloat(),
        photoUri = photoUri
    )
}