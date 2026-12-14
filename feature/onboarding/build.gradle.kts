plugins {
    id("calorie.android.feature")
}

android {
    namespace = "com.mh.calorie.feature.onboarding"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:navigation"))
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.material)

    testImplementation(libs.junit)
}