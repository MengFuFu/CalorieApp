package com.mh.calorie.core.navigation

/**
 * 全 App 的路由名。
 *
 * 规则：跨 feature 跳转只认这里的字符串，不在 feature 之间引用彼此的 Fragment 类或 R.id。
 * 否则 :feature:a 会隐式依赖 :feature:b 的资源，模块边界就废了。
 *
 * 用法：findNavController().navigate(Uri.parse(MomoRoute.WATER_HOME))
 */
object MomoRoute {

    // ---------------- 食物 ----------------
    /** 食物库 */
    const val FOOD_LIBRARY = "momo://food/library"

    /** 自定义食物 */
    const val CUSTOM_FOOD = "momo://food/custom"

    /** AI 拍照页 */
    const val FOOD_CAMERA = "momo://food/camera"

    // ---------------- 记录 ----------------
    /** 体重记录页 */
    const val WEIGHT_RECORD = "momo://record/weight"

    /** 历史体重 */
    const val WEIGHT_HISTORY = "momo://record/weight-history"

    /** 历史围度 */
    const val BODY_HISTORY = "momo://record/body-history"

    /** 记录断食（断食计划 / 倒计时 / 统计都在这一页） */
    const val FASTING_HOME = "momo://record/fasting"

    // ---------------- 运动 ----------------
    /** 运动记录（当月汇总） */
    const val SPORT_RECORD = "momo://sport/record"

    /** 运动库（记一次运动） */
    const val SPORT_LIBRARY = "momo://sport/library"

    /** 新增自定义运动 */
    const val CUSTOM_SPORT = "momo://sport/custom"

    // ---------------- 喝水 ----------------
    /** 喝水首页 */
    const val WATER_HOME = "momo://water/home"

    // ---------------- 账号 ----------------
    /** 登录页 */
    const val AUTH_LOGIN = "momo://auth/login"

    /** 注册页 */
    const val AUTH_REGISTER = "momo://auth/register"

    // ---------------- 统计 ----------------
    /** 统计页 */
    const val STATS_HOME = "momo://stats/home"

    /** 生活美食详情；后接 /日期/索引，例如 momo://stats/life-food/2026-12-01/0 */
    const val LIFE_FOOD_DETAIL = "momo://stats/life-food"
    /** 步数页：首页步数卡点进来 */
    const val STEPS_HOME = "momo://steps/home"

    // -------------------- 习惯 ---------------
    /** 健康习惯列表 */
    const val HABIT_HOME = "momo://habit/home"

    /** 添加习惯 */
    const val HABIT_ADD = "momo://habit/add"

    /** 带日期与餐次打开食物库，例如 momo://food/library?date=2026-12-13&meal=BREAKFAST */
    fun foodLibrary(date: String, meal: String): String =
        "$FOOD_LIBRARY?date=$date&meal=$meal"

    const val ONBOARDING = "momo://onboarding/home"
    const val PLAN_EDIT = "momo://plan/edit"

}