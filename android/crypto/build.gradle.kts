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
