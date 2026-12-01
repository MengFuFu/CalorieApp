package com.mh.calorie.core.data.food

import app.cash.turbine.test
import com.mh.calorie.core.model.CustomFood
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomFoodRepositoryImplTest {

    private val repo = CustomFoodRepositoryImpl()

    @Test
    fun `同名食物再添加是覆盖，不是新增一条`() = runTest {
        repo.add(CustomFood(name = "自制豆浆", qty = 300f, unit = "ml", kcal = 120f))
        repo.add(CustomFood(name = "自制豆浆", qty = 500f, unit = "ml", kcal = 200f))

        repo.observeAll().test {
            val list = awaitItem()
            assertEquals(1, list.size)
            assertEquals(500f, list.single().qty, 0.01f)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `切换收藏只改目标那一条`() = runTest {
        repo.add(CustomFood(name = "A", qty = 1f, unit = "份", kcal = 10f))
        repo.add(CustomFood(name = "B", qty = 1f, unit = "份", kcal = 20f))

        repo.toggleFavorite("A")

        repo.observeAll().test {
            val list = awaitItem()
            assertEquals(true, list.first { it.name == "A" }.favorite)
            assertEquals(false, list.first { it.name == "B" }.favorite)
            cancelAndIgnoreRemainingEvents()
        }
    }
}