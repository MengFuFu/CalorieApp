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

    /** 杩愬姩璁板綍锛堝綋鏈堟眹鎬伙級 */
    const val SPORT_RECORD = "momo://sport/record"

    /** 杩愬姩搴擄紙璁颁竴娆¤繍鍔級 */
    const val SPORT_LIBRARY = "momo://sport/library"

    /** 鏂板鑷畾涔夎繍鍔?*/
    const val CUSTOM_SPORT = "momo://sport/custom"

    /** 鍠濇按锛堥椤碉級 */
    const val WATER_HOME = "momo://water/home"

    /** 鐧诲綍椤?*/
    const val AUTH_LOGIN = "momo://auth/login"

    /** 娉ㄥ唽椤?*/
    const val AUTH_REGISTER = "momo://auth/register"

    /** 缁熻椤?*/
    const val STATS_HOME = "momo://stats/home"

    /** 鐢熸椿缇庨璇︽儏椤碉紱鍚庢帴 /鏃ユ湡/绱㈠紩锛屼緥濡?momo://stats/life-food/2026-12-01/0 */
    const val LIFE_FOOD_DETAIL = "momo://stats/life-food"
}
