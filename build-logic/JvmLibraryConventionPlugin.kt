import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/** core:common / core:model / core:domain 三个纯 JVM 模块的底盘：无 Android 依赖，测试秒级跑 */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")

        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        tasks.withType<KotlinCompile>().configureEach {
            compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        }

        dependencies {
            add("implementation", lib("kotlinx-coroutines-core"))
            add("testImplementation", lib("junit"))
            add("testImplementation", lib("mockk"))
            add("testImplementation", lib("turbine"))
        }
    }
}