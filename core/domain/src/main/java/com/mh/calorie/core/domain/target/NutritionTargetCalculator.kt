package com.mh.calorie.core.domain.target

import com.mh.calorie.core.model.GoalType
import com.mh.calorie.core.model.NutritionTarget
import com.mh.calorie.core.model.Sex
import com.mh.calorie.core.model.UserProfile
import kotlin.math.max

/**
 * 根据启动页收集的档案计算每日营养目标。
 * - BMR 用 Mifflin-St Jeor 公式
 * - 活动系数暂按 1.55（中等活动）固定，因为启动页没有采集活动量
 * - 目标差 = 每周变化 kg × 7700 / 7
 * - 宏量按 碳水 50% / 蛋白质 20% / 脂肪 30% 分配
 */
object NutritionTargetCalculator {

    private const val ACTIVITY_FACTOR = 1.55f
    private const val KCAL_PER_KG = 7700f

    fun calculate(
        profile: UserProfile,
        currentWeightKg: Float = profile.startWeightKg
    ) : NutritionTarget {
        val bmr = 10f * currentWeightKg +
                6.25f * profile.heightCm -
                5f * profile.ageYears.toFloat() +
                when (profile.sex) {
                    Sex.MALE -> 5f
                    Sex.FEMALE -> -161f
                    Sex.UNSPECIFIED -> -78f   // 男女系数平均值，未选性别时兜底
                }

        val tdee = bmr * ACTIVITY_FACTOR
        val delta = profile.weeklyRateKg * KCAL_PER_KG / 7f
        val adjusted = when (profile.goal.goalType) {
            GoalType.LOSE_WEIGHT -> tdee - delta
            GoalType.GAIN_WEIGHT -> tdee + delta
            GoalType.MAINTAIN -> tdee
        }
        val calorie = max(1200f, adjusted)

        return NutritionTarget(
            calorieKcal = calorie,
            carbG = calorie * 0.50f / 4f,
            proteinG = calorie * 0.20f / 4f,
            fatG = calorie * 0.30f / 9f,
        )
    }

}