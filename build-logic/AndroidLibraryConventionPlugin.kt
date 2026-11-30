import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * 所有 Android Library 模块的公共底盘：编译版本、JVM 目标、协程/核心依赖。
 * 各模块自己的 build.gradle.kts 只需要写 namespace 和自己的业务依赖。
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
            // 库模块默认不出 BuildConfig，省一次代码生成
            buildFeatures { buildConfig = false }
        }

        // Kotlin 2.0 起用 compilerOptions，旧的 kotlinOptions 已废弃
        tasks.withType<KotlinCompile>().configureEach {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
                freeCompilerArgs.add("-Xjvm-default=all") // 接口默认方法，便于 domain 用默认实现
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