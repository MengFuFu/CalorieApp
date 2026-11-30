plugins { id("calorie.android.library") }

android {
    namespace = "com.mh.calorie.core.designsystem"   // 与包名一致，R 类独立
}

dependencies {
    api(libs.material)                 // 对外暴露 Material 组件（feature 都会用到）
    api(libs.androidx.constraintlayout)
}