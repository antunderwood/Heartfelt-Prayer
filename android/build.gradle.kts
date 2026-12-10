// Plugin versions live here (once, apply false) so the Kotlin plugin loads in a single classloader; modules apply them without versions.
plugins {
    kotlin("jvm") version "2.1.21" apply false
    kotlin("android") version "2.1.21" apply false
    id("com.android.application") version "8.13.0" apply false
}
