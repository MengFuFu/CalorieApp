package com.mh.calorie.core.domain.usecase

import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.model.MealType
import javax.inject.Inject

/**
 * 为什么组件化项目一定要有 UseCase：
 *  - 跨 feature 复用的逻辑（首页加餐、食物库选完落地、统计重算）只写一份；
 *  - ViewModel 只做「编排 + 转 UiState」，业务规则集中在这里，好测；
 *  - 校验放在这一层，UI 层不和仓库直接纠缠。
 */
class AddFoodLogUseCase @Inject constructor(
    private val repository: FoodLogRepository
){

    /**
     * @param baseQty 一份的重量；kcal/macro 都是「一份」的值，不乘份数（与 FoodLog 的约定一致）
     * @return 失败原因，null 表示成功
     */
    suspend operator fun invoke(
        meal: MealType,
        name: String,
        baseQty: Float,
        unit: String,
        baseKcal: Float,
        carb: Float = 0f,
        protein: Float = 0f,
        fat: Float = 0f
    ): String? {
        // 业务校验：名字为空、热量为负都不许落库
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "食物名称不能为空"
        if (baseKcal < 0f) return "热量不能为负"
        if (baseQty <= 0f) return "份量必须大于 0"

        repository.addOrIncrease(
            date = java.time.LocalDate.now(),
            meal = meal,
            name = trimmed,
            baseQty = baseQty,
            unit = unit,
            baseKcal = baseKcal,
            carb = carb,
            protein = protein,
            fat = fat
        )

        return null
    }

}