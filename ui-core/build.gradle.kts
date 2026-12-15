plugins {
    kotlin("jvm")
}

kotlin { jvmToolchain(21) }

dependencies {
    // 中转层要调用源接口，因此 core 出现在编译期 API 上；
    // 界面（app-android）只依赖本模块定义的 UI 模型，不直接依赖 core。
    api(project(":core"))
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}
