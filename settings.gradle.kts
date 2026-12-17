// MultiComiX：多源漫画客户端（core + 可插拔源 + Android 应用）
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MultiComiX"

include(":core")
include(":ui-core")
include(":source-jm")
include(":source-pica")
include(":source-eh")
include(":probe")
include(":app-android")
include(":baselineprofile")
