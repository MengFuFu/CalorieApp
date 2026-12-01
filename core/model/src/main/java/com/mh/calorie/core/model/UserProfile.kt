package com.mh.calorie.core.model

/**
 * 用户档案与目标（不是“记录”）。
 * 后端起模块 2 后，这份数据由 /api/v1/profile 提供，本地只做缓存。
 */
data class UserProfile(
    val startWeightKg: Float = 55.0f,   // 起始体重（进度条基准）
    val targetWeightKg: Float = 59.9f,  // 目标体重
    val heightCm: Float = 168.0f,       // 身高（算 BMI）
    val bodyFatPercent: Float? = null   // 体脂率，暂时没有来源
)