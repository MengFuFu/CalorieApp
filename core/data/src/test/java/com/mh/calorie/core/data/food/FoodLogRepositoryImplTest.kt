package com.mh.calorie.core.data.food

import app.cash.turbine.test
import com.mh.calorie.core.model.MealType
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import org.junit.Assert.assertEquals


class FoodLogRepositoryImplTest {

    private val repo = FoodLogRepositoryImpl()
    private val today: LocalDate = LocalDate.of(2026, 11, 30)

    @Test
    fun `同名同餐次再添加只增加份数，不产生新记录`() = runTest {
        repo.addOrIncrease(today, MealType.LUNCH, "鸡胸肉", 100f, "g", 133f, 0f, 31f, 1f)
        repo.addOrIncrease(today, MealType.LUNCH, "鸡胸肉", 100f, "g", 133f, 0f, 31f, 1f)

        repo.observeByMeal(today, MealType.LUNCH).test {
            val first = awaitItem()
            assertEquals(1, first.size)
            assertEquals(2, first.single().count)
            assertEquals(266f, first.single().kcal, 0.01f)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observeByMeal 只发射当前餐次`() = runTest {
        repo.addOrIncrease(today, MealType.BREAKFAST, "豆浆", 300f, "ml", 90f, 12f, 6f, 3f)
        repo.addOrIncrease(today, MealType.LUNCH, "米饭", 150f, "g", 174f, 38f, 3f, 1f)

        repo.observeByMeal(today, MealType.LUNCH).test {
            assertEquals(listOf("米饭"), awaitItem().map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `份数减到 0 时整条记录消失`() = runTest {
        val id = repo.addOrIncrease(today, MealType.DINNER, "牛奶", 250f, "ml", 150f, 12f, 8f, 8f)

        repo.decrease(id)

        repo.observeByDate(today).test {
            assertEquals(emptyList<String>(), awaitItem().map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `不同日期互不影响`() = runTest {
        repo.addOrIncrease(today, MealType.SNACK, "苹果", 1f, "个", 60f, 14f, 0f, 0f)
        repo.addOrIncrease(today.minusDays(1), MealType.SNACK, "香蕉", 1f, "个", 90f, 22f, 1f, 0f)

        repo.observeByDate(today).test {
            assertEquals(listOf("苹果"), awaitItem().map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }
}