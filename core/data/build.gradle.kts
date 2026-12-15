plugins {
    id("calorie.android.library")   // Android Library：有 android{}、有 R、有 minSdk，但不会产出 APK
    alias(libs.plugins.ksp)         // Hilt 的注解处理器走 KSP
    alias(libs.plugins.hilt)        // 让本模块的 @Module/@Binds 被 app 的 @HiltAndroidApp 聚合
}

android {
    namespace = "com.mh.calorie.core.data"   // 库必须声明 namespace，它决定本模块 R 的包名
    // 注意：这里没有 applicationId —— 那不是库模块的概念
}

dependencies {
    // api：FoodLogRepository / FoodLog 会出现在别的模块的公开签名里，必须传递
    api(project(":core:domain"))
    api(project(":core:model"))
    api(project(":core:network"))

    // implementation：Constants 只在内部用，不传递
    implementation(project(":core:common"))

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // 只有测试需要：runTest + Turbine
    testImplementation(libs.kotlinx.coroutines.test)
}