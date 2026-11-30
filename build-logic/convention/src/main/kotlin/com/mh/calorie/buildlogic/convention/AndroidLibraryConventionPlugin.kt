package com.mh.calorie.buildlogic.convention

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * 所有 Android Library 模块的公共底盘：编译版本、JVM 目标、协程/测试依赖。
 * 各模块自己的 build.gradle.kts 只需写 namespace 和业务依赖。
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")

        extensions.configure<LibraryExtension> {
            compileSdk = 35
            defaultConfig {
                minSdk = 26
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            testOptions { unitTests.isIncludeAndroidResources = true }
            buildFeatures { buildConfig = false }   // 库模块不出 BuildConfig
        }

        // 项目级 Kotlin 扩展：KGP 2.0 的推荐写法，不再逐个 KotlinCompile 任务配
        extensions.configure<KotlinAndroidProjectExtension> {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
            }
        }

        dependencies {
            add("implementation", lib("androidx-core-ktx"))
            add("implementation", lib("kotlinx-coroutines-android"))
            add("testImplementation", lib("junit"))
            add("testImplementation", lib("mockk"))
            add("testImplementation", lib("turbine"))
        }
    }
}