// 构建脚本的构建：先从本地源码编译出约定插件，再给各模块用
includeBuild("build-logic")

// 插件仓库：限定 google/ 与 com.android/ 走 Google 仓，其余走 Maven Central
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }

}


// 依赖仓库：禁止子模块自己声明仓库，统一在这里管，避免版本漂移
dependencyResolutionManagement {
    // 禁止模块自己声明 repositories，所有仓库集中在上面
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MomoCalorie"

include(":app")
include(":core:common")
include(":core:model")
include(":core:domain")
include(":core:designsystem")
include(":core:ui")
include(":core:navigation")
//include(":core:database")
//include(":core:datastore")
//include(":core:network")
include(":core:data")
include(":feature:home")
include(":feature:record")
include(":feature:food")
include(":feature:sport")
include(":feature:water")
include(":feature:stats")
include(":feature:profile")
include(":feature:plan")
include(":feature:auth")
include(":feature:fasting")
include(":feature:steps")
include(":feature:habit")
include(":feature:onboarding")
