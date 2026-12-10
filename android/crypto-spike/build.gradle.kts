plugins {
    kotlin("jvm") version "2.0.21"
}

repositories { mavenCentral() }


dependencies {
    // Android ships org.json in the platform; the spike pulls it in for JVM tests only.
    implementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed", "skipped"); showStandardStreams = false }
}
