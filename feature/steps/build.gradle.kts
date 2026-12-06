plugins {
    // 约定插件已带好 viewBinding / fragment-ktx / material / hilt / ksp /
    // core:ui / core:designsystem / api core:domain / api core:model / core:navigation / core:common
    id("calorie.android.feature")
}

android {
    // 必须和 Kotlin 包名一致，否则 FragmentStepsBinding 生成到别的包下
    namespace = "com.mh.calorie.feature.steps"
}