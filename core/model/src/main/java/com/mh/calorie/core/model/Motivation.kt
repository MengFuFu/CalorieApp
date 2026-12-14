package com.mh.calorie.core.model

/** 动力来源：只做记录与文案，不参与热量计算 */
enum class Motivation(val label: String) {

    HEALTH("改善健康问题"),
    CONFIDENCE("变得自信美丽"),
    MOMENT("迎接重要时刻")

}