plugins {
    id("calorie.android.library")
}

android {
    namespace = "com.mh.calorie.core.ui"

    buildFeatures {
        // DialogInfoTextBinding / SheetDateWheelBinding 由这个开关生成
        viewBinding = true
    }
}

dependencies {
    // MealType 出现在 MealTypeUi 的公开签名里，必须 api
    api(project(":core:model"))
    // 两个对话框直接继承 Material 的 xxxDialogFragment，消费方编不过就要这个 api
    api(project(":core:designsystem"))
    implementation(libs.androidx.fragment.ktx)
}
