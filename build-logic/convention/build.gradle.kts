plugins {
    `kotlin-dsl` // 让这个模块能用 DSL 写 Plugin<Project>
}

group = "com.mh.calorie.buildlogic"

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(17)) }
}

dependencies {
    // compileOnly：约定插件编译期要看到 AGP / KGP / KSP / Hilt 的类型，
    // 但运行期这些插件由主工程 plugins{} 提供，不能打包进来，否则类冲突
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.hilt.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidLibrary") {
            id = "calorie.android.library"
            implementationClass = "com.mh.calorie.buildlogic.convention.AndroidLibraryConventionPlugin"
        }
        register("androidFeature") {
            id = "calorie.android.feature"
            implementationClass = "com.mh.calorie.buildlogic.convention.AndroidFeatureConventionPlugin"
        }
        register("jvmLibrary") {
            id = "calorie.jvm.library"
            implementationClass = "com.mh.calorie.buildlogic.convention.JvmLibraryConventionPlugin"
        }
    }
}