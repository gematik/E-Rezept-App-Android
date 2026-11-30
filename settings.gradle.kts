@file:Suppress("UnstableApiUsage")

import java.util.Properties

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

gradle.beforeProject {
    // Pass down the TOML path as a property
    rootProject.extensions.extraProperties["libsToml"] =
        rootDir.resolve("gradle/libs.versions.toml")
}

// Resolve Nexus credentials once at the top level so both pluginManagement
// and dependencyResolutionManagement can share them without duplication.
val ciOverridesProps = Properties().apply {
    val f = File("ci/local/ci-overrides.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun resolveProperty(key: String): String? =
    System.getenv(key)
        ?: gradle.startParameter.projectProperties[key]
        ?: ciOverridesProps.getProperty(key)

val nexusUrl: String? = resolveProperty("NEXUS_URL")
val nexusUsername: String? = resolveProperty("NEXUS_USERNAME")
val nexusPassword: String? = resolveProperty("NEXUS_PASSWORD")
val hasNexus = !nexusUrl.isNullOrEmpty() && !nexusUsername.isNullOrEmpty() && !nexusPassword.isNullOrEmpty()
val isJenkins = System.getenv("JENKINS_HOME") != null

// Local builds probe Nexus first and fall back to the public repositories when it is unreachable,
// rate limited (429) or disabled via NEXUS_DISABLED=true. Jenkins always resolves through Nexus only.
fun isNexusReachable(url: String, username: String, password: String): Boolean = runCatching {
    val probe = java.net.URI(url.trimEnd('/') + "/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml").toURL()
    val connection = probe.openConnection() as java.net.HttpURLConnection
    try {
        connection.requestMethod = "HEAD"
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        val auth = java.util.Base64.getEncoder().encodeToString("$username:$password".toByteArray())
        connection.setRequestProperty("Authorization", "Basic $auth")
        connection.responseCode in 200..299
    } finally {
        connection.disconnect()
    }
}.getOrDefault(false)

val useNexus = hasNexus &&
    resolveProperty("NEXUS_DISABLED")?.toBoolean() != true &&
    (isJenkins || isNexusReachable(nexusUrl!!, nexusUsername!!, nexusPassword!!))

if (hasNexus && !useNexus) {
    println("Nexus is disabled or unreachable, resolving dependencies from the public repositories")
}

pluginManagement {
    repositories {
        // pluginManagement is evaluated in stage-1 settings compilation,
        // so compute Nexus credentials locally in this block.
        val pluginCiOverrides = java.util.Properties().apply {
            val f = java.io.File("ci/local/ci-overrides.properties")
            if (f.exists()) f.inputStream().use { this.load(it) }
        }
        fun pluginProperty(key: String): String? =
            System.getenv(key)
                ?: gradle.startParameter.projectProperties[key]
                ?: pluginCiOverrides.getProperty(key)

        val pluginNexusUrl = pluginProperty("NEXUS_URL")
        val pluginNexusUsername = pluginProperty("NEXUS_USERNAME")
        val pluginNexusPassword = pluginProperty("NEXUS_PASSWORD")
        val pluginHasNexus =
            !pluginNexusUrl.isNullOrEmpty() && !pluginNexusUsername.isNullOrEmpty() && !pluginNexusPassword.isNullOrEmpty()
        val pluginIsJenkins = System.getenv("JENKINS_HOME") != null

        fun isPluginNexusReachable(): Boolean = runCatching {
            val probe = java.net.URI(
                pluginNexusUrl!!.trimEnd('/') + "/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml"
            ).toURL()
            val connection = probe.openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                val auth = java.util.Base64.getEncoder()
                    .encodeToString("$pluginNexusUsername:$pluginNexusPassword".toByteArray())
                connection.setRequestProperty("Authorization", "Basic $auth")
                connection.responseCode in 200..299
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)

        val pluginUseNexus = pluginHasNexus &&
            pluginProperty("NEXUS_DISABLED")?.toBoolean() != true &&
            (pluginIsJenkins || isPluginNexusReachable())

        if (pluginUseNexus) {
            // In CI: all plugin resolution goes through Nexus (no direct external calls).
            // The Nexus allRepos group must proxy: gradlePluginPortal, mavenCentral, google,
            // oss.sonatype.org/snapshots and jitpack.io.
            maven {
                name = "nexus-plugins"
                setUrl(pluginNexusUrl!!)
                credentials {
                    username = pluginNexusUsername
                    password = pluginNexusPassword
                }
            }
        }
        if (!pluginIsJenkins || !pluginUseNexus) {
            // Local dev: direct external repos when Nexus is not configured, disabled or unreachable,
            // and as a fallback after Nexus for artifacts it does not proxy.
            maven("https://oss.sonatype.org/content/repositories/snapshots/")
            google()
            gradlePluginPortal()
            mavenCentral()
            maven("https://jitpack.io")
        }
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.codingfeline.buildkonfig") {
                useModule("com.codingfeline.buildkonfig:buildkonfig-gradle-plugin:${requested.version}")
            }
        }
    }
    includeBuild("scripts")
    includeBuild("plugins/technical-requirements-plugin")
}

// Auto-downloads missing JDK for project, does not work on CI
/* plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
} */

dependencyResolutionManagement {

    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        if (useNexus) {
            maven {
                name = "nexus"
                setUrl(nexusUrl!!)
                credentials {
                    username = nexusUsername
                    password = nexusPassword
                }
            }
        } else {
            println("Skipping nexus repository")
        }
        if (!isJenkins || !useNexus) {
            // Local dev: direct external repos when Nexus is not configured, disabled or unreachable,
            // and as a fallback after Nexus for artifacts it does not proxy.
            maven("https://oss.sonatype.org/content/repositories/snapshots/")
            google()
            mavenCentral()
            maven("https://jitpack.io")
        }
    }
}

includeBuild("rules") {
    dependencySubstitution {
        substitute(module("de.gematik.ti.erp.app:rules")).using(project(":"))
    }
}

include(":app:android")
include(":app:android-mock")
include(":app:features")
include(":app:messages")
include(":app:tracker")
include(":app:demo-mode")
include(":app:digas")
include(":app:eu-rezept")
include(":app:push-notifications")
include(":app:navigation")
include(":app:test-tags")
include(":app:test-actions")
include(":common")
include(":core")
include(":database")
include(":erp-model")
include(":fhir-parser")
include(":ui-components")
include(":utils")
include(":ui-components")
include(":mocks")
include(":plugins:technical-requirements-plugin")
include(":app:consent")
include(":app:pkv")

rootProject.name = "E-Rezept"
