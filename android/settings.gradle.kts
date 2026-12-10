pluginManagement {
    repositories { gradlePluginPortal(); google(); mavenCentral() }
}

rootProject.name = "heartfelt-android"

include(":crypto", ":engine")

// The Android app module needs an Android SDK (ANDROID_HOME or sdk.dir in local.properties).
// Without one only the plain-JVM modules are built, which is all CI and the engine tests need.
val hasAndroidSdk =
    System.getenv("ANDROID_HOME") != null ||
        System.getenv("ANDROID_SDK_ROOT") != null ||
        file("local.properties").let { it.exists() && it.readText().contains("sdk.dir") }
if (hasAndroidSdk) include(":app")
