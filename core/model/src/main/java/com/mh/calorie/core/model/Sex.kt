package com.mh.calorie.core.model

/** 性别：后面算 BMR 时要用；UNSPECIFIED 走中性系数 */
enum class Sex(val label: String) {

    MALE("男生"),
    FEMALE("女生"),
    UNSPECIFIED("未设置")

}