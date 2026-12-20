package com.mh.calorie.core.domain.plan

import kotlin.math.abs

object PlanCalculator {

    fun weightProgress(start: Float, current: Float, target: Float): Float {
        val total = target - start
        if (abs(total) < 0.01f) return 0f
        return ((current - start) / total).coerceIn(0f, 1f)
    }

    fun calorieProgress(eaten: Float, target: Float): Float {
        if (target <= 0f) return 0f
        return (eaten / target).coerceIn(0f, 1f)
    }

    fun fastingProgress(elapsedMinutes: Long, targetMinutes: Long): Float {
        if (targetMinutes <= 0L) return 0f
        return (elapsedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)
    }
}