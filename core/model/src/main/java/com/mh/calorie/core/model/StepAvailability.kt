package com.mh.calorie.core.model

/**
 * 步数数据源当前是否可用。
 *
 * 为什么要单独有这个东西：界面显示 0 有两种完全不同的原因——
 *  「今天真的没走路」和「根本读不到传感器」。
 * 不区分的话用户会以为 App 坏了，也看不出该去开权限还是该换手机。
 */
enum class StepAvailability {

    /** 传感器存在且权限齐备，数字可信 */
    OK,

    /** 设备没有 TYPE_STEP_COUNTER（多数平板、部分低端机） */
    NO_SENSOR,

    /** 有传感器但没给「健身运动」权限（Android 10 起必须） */
    PERMISSION_REQUIRED
}