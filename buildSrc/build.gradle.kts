apply(from= "../gradle/loadProps.gradle.kts")

plugins {
    `kotlin-dsl`
}

val googleFormatVersion = extra["googleJavaFormat.version"]
val autostyleVersion = extra["com.github.autostyle.version"]

dependencies {
    implementation("com.google.googlejavaformat:google-java-format:$googleFormatVersion")
    implementation("com.github.autostyle:com.github.autostyle.gradle.plugin:$autostyleVersion")

    // The Eclipse formatter with the same versions as in Autostyle 3.1, so the code style stays the same.
    listOf(
        "com.diffplug.spotless:spotless-eclipse-jdt:4.8.0",
        "com.diffplug.spotless:spotless-eclipse-base:3.2.1",
        "org.eclipse.jdt:org.eclipse.jdt.core:3.19.0",
        "org.eclipse.platform:org.eclipse.core.commands:3.9.500",
        "org.eclipse.platform:org.eclipse.core.contenttype:3.7.400",
        "org.eclipse.platform:org.eclipse.core.jobs:3.10.500",
        "org.eclipse.platform:org.eclipse.core.resources:3.13.500",
        "org.eclipse.platform:org.eclipse.core.runtime:3.16.0",
        "org.eclipse.platform:org.eclipse.equinox.app:1.4.300",
        "org.eclipse.platform:org.eclipse.equinox.common:3.10.500",
        "org.eclipse.platform:org.eclipse.equinox.preferences:3.7.500",
        "org.eclipse.platform:org.eclipse.equinox.registry:3.8.500",
        "org.eclipse.platform:org.eclipse.osgi:3.15.0",
        "org.eclipse.platform:org.eclipse.text:3.9.0"
    ).forEach {
        implementation(it) { isTransitive = false }
    }
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}
