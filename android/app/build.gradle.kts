// Stub Android app module. Only included when an Android SDK is present (see settings.gradle.kts).
// Capacitor shell over the live site (ADR 0002). server.url lives in src/main/assets/capacitor.config.json.
plugins {
    id("com.android.application") version "8.13.0"
    kotlin("android") version "2.1.21"
}

android {
    namespace = "app.heartfelt"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.heartfelt"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

repositories { google(); mavenCentral() }

dependencies {
    implementation(project(":crypto"))
    implementation(project(":engine"))
    implementation("com.capacitorjs:core:8.6.3") // ponytail: Maven artifact, no node toolchain in android/
    implementation("androidx.appcompat:appcompat:1.7.1")
}
