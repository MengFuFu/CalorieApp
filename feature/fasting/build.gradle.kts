plugins {
    // 约定插件已经带好：viewBinding、fragment-ktx、recyclerview、material、
    // core:ui / core:designsystem / api core:domain / api core:model / core:navigation / core:common
    id("calorie.android.feature")
}

android {
    // 关键：namespace 必须和 Kotlin 包名一致，否则 ViewBinding 类生成到别的包下
    namespace = "com.mh.calorie.feature.fasting"
}