plugins {
    id("com.android.application")
    kotlin("plugin.compose")
    // 搬迁自 JMNeXt 的界面代码里有 @Serializable 模型（如壁纸配置），需要序列化插件
    kotlin("plugin.serialization")
}

android {
    namespace = "com.multicomix.android"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.multicomix"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0-preview"
        // 搬迁自 JMNeXt 的 LiteFeatures 读这个编译期常量（主项目用 edition 风味定义 full/lite）；测试包取 lite
        buildConfigField("boolean", "LITE", "true")
    }

    buildFeatures {
        compose = true
        // 搬迁自 JMNeXt 的 LiteFeatures 会读 BuildConfig（例如是否启用精简模式）
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        // 测试安装用 debug 签名；Release 签名由用户掌握，不入仓库
        getByName("debug") { isMinifyEnabled = false }
        getByName("release") { isMinifyEnabled = false }
        // Baseline Profile 的采集目标：与 release 同源代码、不混淆、独立包名可并存安装。
        create("benchmark") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = false
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":ui-core"))
    implementation(project(":source-jm"))
    implementation(project(":source-pica"))
    implementation(project(":source-eh"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // 搬迁自 JMNeXt 的界面组件需要：Coil 3 加载图片、扩展图标集（版本对齐主项目）
    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")
    // 动图 WebP 转 GIF（下载器技术更新）：awebp 解帧 + square gifencoder 编码
    implementation("com.github.penfeizhou.android.animation:awebp:3.0.4")
    implementation("com.squareup:gifencoder:0.10.1")
    // 技术储备：标签采集的后台上传调度（与 JMNeXt 对齐）
    implementation("androidx.work:work-runtime:2.10.0")
    // Baseline Profile 的运行时安装器
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // 技术储备：真实背景采样玻璃（haze 2.1）
    implementation("dev.chrisbanes.haze:haze:2.1.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.1.0")
    // 只保留 core 的 Icons / materialIcon 基础设施；实际图标已迁入本地 icons/，
    // 不再引入 material-icons-extended（上万个类）。
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")
    // Android 模块的单元测试走 JUnit4 运行器（kotlin("test") 在此不会解析到实现）
    testImplementation("junit:junit:4.13.2")
    testImplementation(kotlin("test-junit"))
}
