// 独立构建：它是「构建脚本的构建」，与主工程隔离，升级不影响 app 编译
dependencyResolutionManagement {
    repositories {
        // 插件自己也依赖 AGP / Kotlin Gradle Plugin，需要能解析到
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    // 把主工程的版本目录借过来，约定插件里就能按 libs 别名取依赖
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }
    }
}
rootProject.name = "build-logic"
include(":convention")