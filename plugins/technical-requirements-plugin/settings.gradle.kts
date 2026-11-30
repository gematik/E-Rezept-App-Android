rootProject.name = "technical-requirements-plugin"

pluginManagement {
    repositories {
        val ciOverrides = java.util.Properties().apply {
            val f = java.io.File("../../ci/local/ci-overrides.properties")
            if (f.exists()) f.inputStream().use { this.load(it) }
        }
        fun resolveProperty(key: String): String? =
            System.getenv(key)
                ?: gradle.startParameter.projectProperties[key]
                ?: ciOverrides.getProperty(key)

        val nexusUrl = resolveProperty("NEXUS_URL")
        val nexusUsername = resolveProperty("NEXUS_USERNAME")
        val nexusPassword = resolveProperty("NEXUS_PASSWORD")
        val hasNexus =
            !nexusUrl.isNullOrEmpty() && !nexusUsername.isNullOrEmpty() && !nexusPassword.isNullOrEmpty()
        val isJenkins = System.getenv("JENKINS_HOME") != null

        // Local builds fall back to the public repositories when Nexus is unreachable,
        // rate limited (429) or disabled via NEXUS_DISABLED=true. Jenkins always uses Nexus only.
        fun isNexusReachable(): Boolean = runCatching {
            val probe = java.net.URI(
                nexusUrl!!.trimEnd('/') + "/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml"
            ).toURL()
            val connection = probe.openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                val auth = java.util.Base64.getEncoder().encodeToString("$nexusUsername:$nexusPassword".toByteArray())
                connection.setRequestProperty("Authorization", "Basic $auth")
                connection.responseCode in 200..299
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)

        val useNexus = hasNexus &&
            resolveProperty("NEXUS_DISABLED")?.toBoolean() != true &&
            (isJenkins || isNexusReachable())

        if (useNexus) {
            maven {
                name = "nexus-technical-plugins"
                setUrl(nexusUrl!!)
                credentials {
                    username = nexusUsername
                    password = nexusPassword
                }
            }
        }
        if (!isJenkins || !useNexus) {
            google()
            gradlePluginPortal()
            mavenCentral()
        }
    }
}

dependencyResolutionManagement {
    repositories {
        val ciOverrides = java.util.Properties().apply {
            val f = java.io.File("../../ci/local/ci-overrides.properties")
            if (f.exists()) f.inputStream().use { this.load(it) }
        }
        fun resolveProperty(key: String): String? =
            System.getenv(key)
                ?: gradle.startParameter.projectProperties[key]
                ?: ciOverrides.getProperty(key)

        val nexusUrl = resolveProperty("NEXUS_URL")
        val nexusUsername = resolveProperty("NEXUS_USERNAME")
        val nexusPassword = resolveProperty("NEXUS_PASSWORD")
        val hasNexus =
            !nexusUrl.isNullOrEmpty() && !nexusUsername.isNullOrEmpty() && !nexusPassword.isNullOrEmpty()
        val isJenkins = System.getenv("JENKINS_HOME") != null

        fun isNexusReachable(): Boolean = runCatching {
            val probe = java.net.URI(
                nexusUrl!!.trimEnd('/') + "/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml"
            ).toURL()
            val connection = probe.openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                val auth = java.util.Base64.getEncoder().encodeToString("$nexusUsername:$nexusPassword".toByteArray())
                connection.setRequestProperty("Authorization", "Basic $auth")
                connection.responseCode in 200..299
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)

        val useNexus = hasNexus &&
            resolveProperty("NEXUS_DISABLED")?.toBoolean() != true &&
            (isJenkins || isNexusReachable())

        if (useNexus) {
            maven {
                name = "nexus-technical-deps"
                setUrl(nexusUrl!!)
                credentials {
                    username = nexusUsername
                    password = nexusPassword
                }
            }
        }
        if (!isJenkins || !useNexus) {
            google()
            mavenCentral()
        }
    }
}
