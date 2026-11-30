package com.mh.calorie.buildlogic.convention
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.provider.Provider
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** 在约定插件里拿到主工程的版本目录（插件代码里拿不到 libs.xxx 访问器，只能这样取） */
internal val Project.libs get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** 按别名取依赖，取不到就直接构建失败——比手写字符串坐标安全 */
internal fun Project.lib(alias: String): Provider<MinimalExternalModuleDependency> =
    libs.findLibrary(alias).orElseThrow {
        IllegalStateException("libs.versions.toml 里没有库别名「$alias」")
    }