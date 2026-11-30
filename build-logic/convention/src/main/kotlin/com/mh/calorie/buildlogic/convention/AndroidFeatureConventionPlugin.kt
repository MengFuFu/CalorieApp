package com.mh.calorie.buildlogic.convention
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.api.JavaVersion
import org.gradle.kotlin.dsl.dependencies

/**
 * feature 模块专用约定：库底盘 + ViewBinding + Hilt + 只允许依赖 core:*。
 * 这个类就是「架构约束」的落地处——feature 想依赖 core:data 必须来这里改，改不动就说明设计错了。
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("calorie.android.library")
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")

        extensions.configure<LibraryExtension> {
            buildFeatures {
                viewBinding = true   // feature 都有布局
                buildConfig = false
            }
        }

        dependencies {
            // 架构允许的 6 个 core 依赖，全部写死在这里，单个 feature 不需要重复声明
            add("implementation", project(":core:ui"))
            add("implementation", project(":core:designsystem"))
            add("api", project(":core:domain"))      // api：feature 对外暴露的签名里会出现领域模型
            add("api", project(":core:model"))
            add("implementation", project(":core:navigation"))
            add("implementation", project(":core:common"))

            add("implementation", lib("androidx-fragment-ktx"))
            add("implementation", lib("androidx-recyclerview"))
            add("implementation", lib("androidx-navigation-fragment"))
            add("implementation", lib("androidx-lifecycle-runtime-ktx"))
            add("implementation", lib("androidx-lifecycle-viewmodel-ktx"))
            add("implementation", lib("material"))

            add("implementation", lib("hilt-android"))
            add("ksp", lib("hilt-compiler"))
        }
    }
}