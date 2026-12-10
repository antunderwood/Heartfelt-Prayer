// Spoken session engine: plain JVM, no Android types, no dependency on the crypto module
// (decryption is injected), so it is testable anywhere.
plugins {
    kotlin("jvm") version "2.1.21"
}

repositories { mavenCentral() }

dependencies {
    // Android ships org.json in the platform; pulled in for JVM tests only.
    compileOnly("org.json:json:20240303")
    testImplementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed", "skipped"); showStandardStreams = false }
}
