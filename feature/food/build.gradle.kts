plugins {
    id("calorie.android.feature")   // 帮你带上 viewBinding + Hilt + KSP + core:ui/designsystem/domain/model/navigation/common
}

android {
    namespace = "com.mh.calorie.feature.food"
    // 没有 applicationId —— 它是 library
}

dependencies {
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
}