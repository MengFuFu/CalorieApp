package com.mh.calorie.feature.plan

import com.mh.calorie.core.domain.plan.PlanCalculator
import com.mh.calorie.core.model.NutritionTarget
import java.time.LocalDate

data class PlanUiState(
    val goalLabel: String = "我要维持",
    val planDays: Int = 90,
    val weeklyRateKg: Float = 0.8f,
    val startWeightKg: Float = 55f,
    val currentWeightKg: Float = 55f,
    val targetWeightKg: Float = 59.9f,
    val weightProgress: Float = 0f,
    val onboarded: Boolean = false,
    val target: NutritionTarget = NutritionTarget.DEFAULT,
    val eatenKcal: Float = 0f,
    val eatenCarbG: Float = 0f,
    val eatenProteinG: Float = 0f,
    val eatenFatG: Float = 0f,
    val fastingActive: Boolean = false,
    val fastingPlanLabel: String = "",
    val fastingElapsedMinutes: Long = 0L,
    val fastingTargetMinutes: Long = 0L,
    val todaySportCount: Int = 0,
    val todaySportKcal: Float = 0f,
    val weekSportKcal: Float = 0f,
    val todayDate: LocalDate = LocalDate.now()
) {
    val kcalLeft: Float get() = (target.calorieKcal - eatenKcal).coerceAtLeast(0f)
    val kcalOver: Float get() = (eatenKcal - target.calorieKcal).coerceAtLeast(0f)
    val calorieProgress: Float get() = PlanCalculator.calorieProgress(eatenKcal, target.calorieKcal)
    val fastingProgress: Float get() = PlanCalculator.fastingProgress(fastingElapsedMinutes, fastingTargetMinutes)
}