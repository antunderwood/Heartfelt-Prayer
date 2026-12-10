// Stub Android app module. Only included when an Android SDK is present (see settings.gradle.kts).
// NOT yet built by CI; first verified by whoever opens android/ in Android Studio (ticket #5 grows it).
plugins {
    id("com.android.application") version "8.13.0"
    kotlin("android") version "2.1.21"
}

android {
    namespace = "app.heartfelt"
    compileSdk = 35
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
}
