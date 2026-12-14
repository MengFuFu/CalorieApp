package com.mh.calorie.core.data.target

import com.mh.calorie.core.data.profile.InMemoryUserProfileRepository
import com.mh.calorie.core.data.weight.WeightRecordRepositoryImpl
import com.mh.calorie.core.model.NutritionTarget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 目标仓储的单元测试：目前只保证"默认值稳定发出"，等接入热量引擎后再补计算用例。 */
class InMemoryTargetRepositoryTest {

    @Test
    fun `默认目标与设计稿一致`() = runTest {
        val repo = InMemoryTargetRepository(
            InMemoryUserProfileRepository(),
            WeightRecordRepositoryImpl()
        )

        val target = repo.observe().first()

        assertEquals(NutritionTarget.DEFAULT, target)
    }

    @Test
    fun `三大宏量加起来不超过热量上限`() = runTest {
        val target = InMemoryTargetRepository(
            InMemoryUserProfileRepository(),
            WeightRecordRepositoryImpl()
        ).observe().first()

        // 碳水和蛋白各 4kcal/g、脂肪 9kcal/g，按这个换算不能超过总热量太多
        val kcalFromMacro = target.carbG * 4 + target.proteinG * 4 + target.fatG * 9
        assertTrue(kcalFromMacro <= target.calorieKcal * 1.1f)
        assertTrue(kcalFromMacro >= target.calorieKcal * 0.9f)
    }
}
