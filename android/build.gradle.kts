// Plugins are declared once here (apply false) and applied without versions in the modules,
// so Gradle loads each of them a single time (avoids "Kotlin Gradle plugin was loaded multiple times").
plugins {
    kotlin("jvm") version "2.1.21" apply false
    kotlin("android") version "2.1.21" apply false
    id("com.android.application") version "8.13.0" apply false
}
