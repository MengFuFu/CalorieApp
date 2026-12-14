package com.mh.calorie.core.model

/** 信息收集里的 4 个目标；三向热量引擎只认 3 个 GoalType，所以在这里做映射 */
enum class GoalChoice(val label: String, val goalType: GoalType) {

    LOSE_FAT("我要减脂", GoalType.LOSE_WEIGHT),
    GAIN_MUSCLE("我要增肌", GoalType.GAIN_WEIGHT),
    SHAPE("我要塑形", GoalType.LOSE_WEIGHT),
    MAINTAIN("我要维持", GoalType.MAINTAIN)

}