import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { id("calorie.jvm.library") }

java {
    // 原来这里是空的 java {}，补上真正的编译级别
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
    // 原来这里还有 jvmToolchain(8)：工具链 8 却要求编译出 17 字节码，
    // 必然报 "Inconsistent JVM-target compatibility"，已删除
}

dependencies {
    // domain 只认识模型，不认识 Room/Retrofit
    api(project(":core:model"))
    api(project(":core:common"))

    // UseCase 用 @Inject 标记构造函数，交给上层（feature 里的 Hilt）生成实例。
    // 用 api 而不是 implementation：只要依赖了 core:domain 的模块，都应该能看到这个注解库。
    api(libs.javax.inject)
}