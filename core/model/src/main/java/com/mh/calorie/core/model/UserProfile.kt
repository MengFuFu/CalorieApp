package com.mh.calorie.core.model

/**
 * 用户档案与目标（不是“记录”）。
 * 后端起模块 2 后，这份数据由 /api/v1/profile 提供，本地只做缓存。
 */
data class UserProfile(
    val startWeightKg: Float = 55.0f,   // 起始体重，作为体重进度条的基准值
    val targetWeightKg: Float = 59.9f,  // 目标体重
    val heightCm: Float = 168.0f,       // 身高，用来计算 BMI
    val bodyFatPercent: Float? = null,   // 体脂率，暂时没有数据源，可为空
    val sex: Sex = Sex.UNSPECIFIED,     // 性别，默认未选择
    val ageYears: Int = 25,             // 年龄（周岁）
    val goal: GoalChoice = GoalChoice.MAINTAIN, // 目标类型：增肌/减脂/维持等
    val motivation: Motivation? = null, // 减重动机，可选字段
    val planDays: Int = 90,             // 计划总天数
    val weeklyRateKg: Float = 0.8f,     // 每周预期变化体重（kg）
    val onboarded: Boolean = false      // 是否完成引导流程
)
