package com.mh.calorie.core.data.food

import com.mh.calorie.core.domain.repository.CustomFoodRepository
import com.mh.calorie.core.model.CustomFood
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.CustomFoodDto
import com.mh.calorie.core.network.CustomFoodRequestDto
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
class RemoteCustomFoodRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : CustomFoodRepository {

    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<CustomFood>>(emptyList())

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

    override fun observeAll(): Flow<List<CustomFood>> = _items.asStateFlow()

    override suspend fun add(food: CustomFood) {
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(food)
            return
        }
        try {
            val dto = api.addCustomFood(
                CustomFoodRequestDto(
                    name = food.name,
                    qty = food.qty.toDouble(),
                    unit = food.unit,
                    kcal = food.kcal.toDouble(),
                    protein = food.protein.toDouble(),
                    fat = food.fat.toDouble(),
                    carb = food.carb.toDouble(),
                    photoUri = food.photoUri,
                    favorite = food.favorite
                )
            ).requireData()
            val model = dto?.toModel() ?: food
            mutex.withLock {
                _items.value = _items.value.filterNot { it.name == model.name } + model
            }
        } catch (_: Exception) {
            addLocal(food)
        }
    }

    override suspend fun toggleFavorite(name: String) {
        if (tokenStore.token().isNullOrBlank()) {
            toggleLocal(name)
            return
        }
        try {
            val dto = api.toggleCustomFoodFavorite(name).requireData()
            val model = dto?.toModel()
            if (model != null) {
                mutex.withLock {
                    _items.value = _items.value.map {
                        if (it.name == model.name) model else it
                    }
                }
            } else {
                toggleLocal(name)
            }
        } catch (_: Exception) {
            toggleLocal(name)
        }
    }

    override suspend fun byName(name: String): CustomFood? {
        if (tokenStore.token().isNullOrBlank()) {
            return _items.value.firstOrNull { it.name == name }
        }
        return try {
            api.customFoodByName(name).requireData()?.toModel()
                ?: _items.value.firstOrNull { it.name == name }
        } catch (_: Exception) {
            _items.value.firstOrNull { it.name == name }
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.customFoods()
                .requireData()
                .orEmpty()
                .map { it.toModel() }
            mutex.withLock {
                _items.value = list
            }
        } catch (_: Exception) {
            // 网络失败保留当前列表
        }
    }

    private suspend fun addLocal(food: CustomFood) {
        mutex.withLock {
            _items.value = _items.value.filterNot { it.name == food.name } + food
        }
    }

    private suspend fun toggleLocal(name: String) {
        mutex.withLock {
            _items.value = _items.value.map {
                if (it.name == name) it.copy(favorite = !it.favorite) else it
            }
        }
    }

    private fun CustomFoodDto.toModel(): CustomFood = CustomFood(
        name = name,
        qty = qty.toFloat(),
        unit = unit,
        kcal = kcal.toFloat(),
        protein = protein.toFloat(),
        fat = fat.toFloat(),
        carb = carb.toFloat(),
        photoUri = photoUri,
        favorite = favorite
    )
}