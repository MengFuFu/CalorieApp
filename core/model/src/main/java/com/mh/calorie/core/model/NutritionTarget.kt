package com.mh.calorie.core.model

/**
 * 每日营养目标：热量 + 三大宏量（克）。
 *
 * 它不是用户手填的常数，而是「用户档案（体重/身高/年龄/性别）+ 目标类型」算出来的结果，
 * 所以单独建一个模型；等 M5 的热量引擎接进来时，只要换 TargetRepository 的实现即可。
 */
data class NutritionTarget(
    val calorieKcal: Float,
    val carbG: Float,
    val proteinG: Float,
    val fatG: Float,
) {
    companion object {
        /** 默认目标：按设计稿那组数字（维持型 55kg），引擎接进来之前先用它 */
        val DEFAULT = NutritionTarget(
            calorieKcal = 2204f,
            carbG = 284.76f,
            proteinG = 114.96f,
            fatG = 68.77f,
        )
    }
}
