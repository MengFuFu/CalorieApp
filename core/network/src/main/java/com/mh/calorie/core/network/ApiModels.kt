package com.mh.calorie.core.network

import kotlinx.serialization.Serializable

// ---------- 用户 / 认证 ----------

@Serializable
data class RegisterRequestDto(
    val account: String,
    val password: String,
    val confirm: String
)

@Serializable
data class LoginRequestDto(
    val account: String,
    val password: String
)

@Serializable
data class AuthResponseDto(
    val userId: Long,
    val account: String,
    val nickname: String? = null,
    val token: String
)

@Serializable
data class UserInfoDto(
    val id: Long,
    val account: String,
    val nickname: String? = null,
    val avatarUrl: String? = null,
    val createdAt: String? = null
)

// ---------- 用户档案 / 营养目标 ----------

@Serializable
data class UserProfileDto(
    val startWeightKg: Double = 55.0,
    val targetWeightKg: Double = 59.9,
    val heightCm: Double = 168.0,
    val bodyFatPercent: Double? = null,
    val sex: String = "UNSPECIFIED",
    val ageYears: Int = 25,
    val goal: String = "MAINTAIN",
    val motivation: String? = null,
    val planDays: Int = 90,
    val weeklyRateKg: Double = 0.8,
    val onboarded: Boolean = false
)

@Serializable
data class NutritionTargetDto(
    val calorieKcal: Double,
    val carbG: Double,
    val proteinG: Double,
    val fatG: Double
)

// ---------- 体重 ----------

@Serializable
data class WeightRecordDto(
    val id: Long? = null,
    val userId: Long? = null,
    val recordedAt: String,
    val weightKg: Double,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class WeightRecordRequestDto(
    val recordedAt: String,
    val weightKg: Double
)

// ---------- 食物 ----------

@Serializable
data class FoodLogDto(
    val id: Long? = null,
    val userId: Long? = null,
    val recordedAt: String,
    val meal: String,
    val name: String,
    val baseQty: Double,
    val unit: String,
    val baseKcal: Double,
    val baseCarb: Double,
    val baseProtein: Double,
    val baseFat: Double,
    val count: Int = 1,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class FoodLogAddRequestDto(
    val recordedAt: String,
    val meal: String,
    val name: String,
    val baseQty: Double,
    val unit: String,
    val baseKcal: Double,
    val baseCarb: Double,
    val baseProtein: Double,
    val baseFat: Double
)

// ---------- 喝水 ----------

@Serializable
data class WaterRecordDto(
    val id: Long? = null,
    val userId: Long? = null,
    val recordedAt: String,
    val ml: Int,
    val ratio: Int = 100,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class WaterRecordRequestDto(
    val recordedAt: String,
    val ml: Int,
    val ratio: Int = 100
)

// ---------- 运动 ----------

@Serializable
data class SportRecordDto(
    val id: Long? = null,
    val userId: Long? = null,
    val recordedAt: String,
    val name: String,
    val quantity: Double,
    val unitLabel: String,
    val kcal: Double,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class SportRecordRequestDto(
    val recordedAt: String,
    val name: String,
    val quantity: Double,
    val unitLabel: String,
    val kcal: Double
)

// ---------- 自定义食物 / 运动 ----------

@Serializable
data class CustomFoodDto(
    val id: Long? = null,
    val userId: Long? = null,
    val name: String,
    val qty: Double,
    val unit: String,
    val kcal: Double,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carb: Double = 0.0,
    val photoUri: String? = null,
    val favorite: Boolean = false
)

@Serializable
data class CustomFoodRequestDto(
    val name: String,
    val qty: Double,
    val unit: String,
    val kcal: Double,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carb: Double = 0.0,
    val photoUri: String? = null,
    val favorite: Boolean = false
)

@Serializable
data class CustomSportDto(
    val id: Long? = null,
    val userId: Long? = null,
    val name: String,
    val minutes: Int,
    val kcal: Double,
    val photoUri: String? = null
)

@Serializable
data class CustomSportRequestDto(
    val name: String,
    val minutes: Int,
    val kcal: Double,
    val photoUri: String? = null
)

// ---------- 围度 ----------

@Serializable
data class BodyMeasurementDto(
    val id: Long? = null,
    val userId: Long? = null,
    val recordedAt: String,
    val part: String,
    val valueCm: Double
)

@Serializable
data class BodyMeasurementRequestDto(
    val recordedAt: String,
    val part: String,
    val valueCm: Double
)

// ---------- 断食 ----------

@Serializable
data class FastingSessionDto(
    val id: Long? = null,
    val userId: Long? = null,
    val plan: String,
    val startedAt: String,
    val endedAt: String? = null,
    val cancelled: Boolean = false
)

@Serializable
data class FastingStartRequestDto(
    val plan: String,
    val startedAt: String
)

@Serializable
data class FastingEndRequestDto(
    val endedAt: String? = null
)

// ---------- 习惯 ----------

@Serializable
data class HabitDto(
    val id: Long,
    val name: String,
    val category: String,
    val dates: List<String> = emptyList(),
    val auto: Boolean = false
)

@Serializable
data class HabitTemplateDto(
    val name: String,
    val category: String
)

// ---------- 步数 ----------

@Serializable
data class StepCountDto(
    val date: String,
    val steps: Int,
    val distanceKm: Double,
    val kcal: Double
)

@Serializable
data class StepDailyRequestDto(
    val date: String? = null,
    val steps: Int
)

// ---------- AI 食物识别 ----------
/**
 * 后端返回：
 * {
 *   "code": 0,
 *   "message": "success",
 *   "data": {
 *     "items": [
 *       {
 *         "name": "水煮蛋",
 *         "confidence": 0.95,
 *         "estimatedGrams": 25.0
 *       }
 *     ]
 *   }
 * }
 */

@Serializable
data class FoodRecognitionItemDto(
    val name: String,
    val confidence: Double = 0.0,
    val estimatedGrams: Double = 0.0
)

@Serializable
data class FoodRecognitionResponseDto(
    val items: List<FoodRecognitionItemDto> = emptyList()
)