plugins {
    id("calorie.android.library")   // androidx core-ktx / coroutines / junit 已由约定插件带上
}

android {
    namespace = "com.mh.calorie.core.ui"
}

dependencies {
    api(project(":core:model"))     // MealType 出现在公开签名里
}