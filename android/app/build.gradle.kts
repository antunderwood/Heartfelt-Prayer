// Stub Android app module. Only included when an Android SDK is present (see settings.gradle.kts).
// Capacitor shell over the live site (ADR 0002). server.url lives in src/main/assets/capacitor.config.json.
plugins {
    id("com.android.application")
    kotlin("android")
}

val musicAssets = layout.buildDirectory.dir("generated/music")
val copyMusic = tasks.register<Copy>("copyMusic") {
    from(rootProject.file("../static/music"))
    into(musicAssets.map { it.dir("music") })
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
    // The tracks are the web app's own files (static/music), bundled so they play with no signal.
    androidResources { noCompress += "m4a" } // MediaPlayer needs openFd, which needs them stored uncompressed
    sourceSets["main"].assets.srcDir(musicAssets)
}

tasks.named("preBuild") { dependsOn(copyMusic) } // the files(...).builtBy wiring never ran, so no tracks shipped

repositories { google(); mavenCentral() }

dependencies {
    implementation(project(":crypto"))
    implementation(project(":engine"))
    implementation("com.capacitorjs:core:8.6.3") // ponytail: Maven artifact, no node toolchain in android/
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.media:media:1.7.0") // MediaBrowserServiceCompat, the Android Auto entry point
}
