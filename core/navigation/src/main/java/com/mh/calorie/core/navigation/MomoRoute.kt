package com.mh.calorie.core.navigation

/**
 * 全 App 的路由名。跨 feature 跳转只认这里的字符串，
 * 不在 feature 之间引用彼此的 Fragment 类或 R.id —— 这是「物理隔离」真正生效的地方。
 */
object MomoRoute {
    const val FOOD_LIBRARY = "momo://food/library"
    const val CUSTOM_FOOD = "momo://food/custom"

    const val WEIGHT_RECORD = "momo://record/weight"
    const val WEIGHT_HISTORY = "momo://record/weight-history"
    const val BODY_HISTORY = "momo://record/body-history"
}