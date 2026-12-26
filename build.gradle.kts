import org.jetbrains.changelog.Changelog
import org.jetbrains.changelog.markdownToHTML
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin)
    alias(libs.plugins.intelliJPlatform)
    alias(libs.plugins.changelog)
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

val isCi = providers.environmentVariable("CI").map(String::toBoolean).getOrElse(false)

// -PlocalIdePath=... wins over the git-ignored local.properties file.
val localIdePath: String? = providers.gradleProperty("localIdePath")
    .orElse(
        providers.fileContents(layout.projectDirectory.file("local.properties")).asText.map { text ->
            Properties().apply { load(text.reader()) }.getProperty("localIdePath").orEmpty()
        },
    )
    .orNull
    ?.takeIf(String::isNotBlank)

if (localIdePath == null && !isCi) {
    throw GradleException(
        "localIdePath is not set. Point it to an installed IntelliJ IDEA, for example in local.properties:\n" +
            "  localIdePath=/Applications/IntelliJ IDEA.app\n" +
            "Local builds never download an IDE.",
    )
}
if (localIdePath != null && !file(localIdePath).exists()) {
    throw GradleException("localIdePath does not exist: $localIdePath")
}

repositories {
    mavenCentral()
    intellijPlatform {
        if (localIdePath != null) {
            // Only libraries and tools: the IDE installers repository is deliberately not declared.
            localPlatformArtifacts()
            releases()
            intellijDependencies()
        } else {
            defaultRepositories()
        }
    }
}

dependencies {
    testImplementation(libs.junit)

    intellijPlatform {
        if (localIdePath != null) {
            local(localIdePath)
        } else {
            intellijIdea(providers.gradleProperty("platformVersion"))
        }
        testFramework(TestFrameworkType.Platform)
        pluginVerifier("1.411")
        zipSigner()
    }
}

kotlin {
    jvmToolchain(25)
}

intellijPlatform {
    projectName = providers.gradleProperty("pluginName")
    instrumentCode = false

    pluginConfiguration {
        version = providers.gradleProperty("pluginVersion")

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }

        // The Marketplace description is the marked section of README.md.
        description = providers.fileContents(layout.projectDirectory.file("README.md")).asText.map {
            val start = "<!-- Plugin description -->"
            val end = "<!-- Plugin description end -->"
            with(it.lines()) {
                if (!containsAll(listOf(start, end))) {
                    throw GradleException("Plugin description section not found in README.md:\n$start ... $end")
                }
                subList(indexOf(start) + 1, indexOf(end)).joinToString("\n").let(::markdownToHTML)
            }
        }

        val changelog = project.changelog
        changeNotes = providers.gradleProperty("pluginVersion").map { pluginVersion ->
            with(changelog) {
                renderItem(
                    (getOrNull(pluginVersion) ?: getUnreleased()).withHeader(false).withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }
    }

    pluginVerification {
        ides {
            if (localIdePath != null) {
                local(localIdePath)
            } else {
                create(IntelliJPlatformType.IntellijIdea, providers.gradleProperty("platformVersion"))
            }
        }
    }

    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
        // 2.1.0-beta.1 goes to the "beta" channel, 2.1.0 to "default", the one users get.
        channels = providers.gradleProperty("pluginVersion").map {
            listOf(it.substringAfter('-', "").substringBefore('.').ifEmpty { "default" })
        }
    }
}

changelog {
    groups.empty()
    repositoryUrl = providers.gradleProperty("pluginRepositoryUrl")
}

tasks {
    publishPlugin {
        dependsOn(patchChangelog)
    }
}
