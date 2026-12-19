import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome

class ModuleBoundariesTest {
    @Test
    fun `presenters and UIs never depend on each other`() {
        assertNotNull(boundaryViolation(":feature-search-presenter", ":feature-search-ui"))
        assertNotNull(boundaryViolation(":feature-search-presenter", ":app-common-ui"))
        assertNotNull(boundaryViolation(":feature-search-presenter", ":ui-resources"))
        assertNotNull(boundaryViolation(":app-common-presenter", ":ui-designsystem"))
        assertNotNull(boundaryViolation(":feature-search-ui", ":feature-search-presenter"))
        assertNotNull(boundaryViolation(":feature-search-ui", ":app-common-presenter"))
        assertNotNull(boundaryViolation(":app-common-ui", ":app-common-presenter"))
    }

    @Test
    fun `features meet only through API modules`() {
        assertNull(boundaryViolation(":feature-search-presenter", ":feature-profile-api"))
        assertNotNull(boundaryViolation(":feature-search-presenter", ":feature-profile-presenter"))
        assertNotNull(boundaryViolation(":feature-search-ui", ":feature-profile-ui"))
        assertNotNull(boundaryViolation(":app-fixtures", ":feature-profile-ui"))
    }

    @Test
    fun `API modules depend only on contracts and core`() {
        assertNull(boundaryViolation(":feature-search-api", ":app-common-api"))
        assertNull(boundaryViolation(":feature-search-api", ":feature-profile-api"))
        assertNull(boundaryViolation(":app-common-api", ":core-model"))
        assertNull(boundaryViolation(":feature-search-api", ":core-textfield"))
        assertNotNull(boundaryViolation(":feature-search-api", ":feature-search-presenter"))
        assertNotNull(boundaryViolation(":feature-search-api", ":app-common-ui"))
        assertNotNull(boundaryViolation(":app-common-api", ":app-fixtures"))
    }

    @Test
    fun `API modules never depend on the data layer or the atproto client`() {
        assertNotNull(boundaryViolation(":app-common-api", ":core-data"))
        assertNotNull(boundaryViolation(":feature-login-api", ":core-data"))
        assertNotNull(boundaryViolation(":feature-login-api", ":core-atproto"))
        assertNotNull(boundaryViolation(":app-common-api", ":core-atproto"))
        assertNotNull(boundaryViolation(":app-common-api", ":core-data-base"))
        assertNotNull(boundaryViolation(":feature-login-api", ":core-data-base"))
        // Their presenters and the shared presenter helpers take the repositories.
        assertNull(boundaryViolation(":feature-login-presenter", ":core-data"))
        assertNull(boundaryViolation(":app-common-presenter", ":core-data"))
    }

    @Test
    fun `design-system modules depend on the pure models, never on the data layer`() {
        assertNull(boundaryViolation(":ui-designsystem", ":core-model"))
        assertNotNull(boundaryViolation(":ui-designsystem", ":core-data"))
        assertNotNull(boundaryViolation(":ui-resources", ":core-data"))
        assertNotNull(boundaryViolation(":ui-designsystem", ":core-data-base"))
        assertNotNull(boundaryViolation(":ui-resources", ":core-data-base"))
    }

    @Test
    fun `the data layer's shared plumbing names no domain`() {
        assertNotNull(boundaryViolation(":core-data-base", ":core-data"))
        assertNull(boundaryViolation(":core-data-base", ":core-model"))
        assertNull(boundaryViolation(":core-data-base", ":core-atproto"))
        assertNull(boundaryViolation(":core-data", ":core-data-base"))
        assertNull(boundaryViolation(":feature-login-presenter", ":core-data-base"))
    }

    @Test
    fun `the bottom layer of the domains builds on the plumbing alone`() {
        val domains = listOf(":core-data-feedstate", ":core-data-auth", ":core-data-moderation", ":core-data-recording")
        for (domain in domains) {
            assertNotNull(boundaryViolation(domain, ":core-data"))
            assertNotNull(boundaryViolation(":core-data-base", domain))
            assertNull(boundaryViolation(domain, ":core-data-base"))
            assertNull(boundaryViolation(":core-data", domain))
            assertNull(boundaryViolation(":feature-login-presenter", domain))
            assertNotNull(boundaryViolation(":feature-login-api", domain))
            assertNotNull(boundaryViolation(":ui-designsystem", domain))
            for (other in domains - domain) assertNotNull(boundaryViolation(domain, other))
        }
        assertNull(boundaryViolation(":core-data-recording", ":core-location"))
    }

    @Test
    fun `the activity domain sits on the bottom layer and under the rest`() {
        assertNotNull(boundaryViolation(":core-data-activity", ":core-data"))
        assertNotNull(boundaryViolation(":core-data-base", ":core-data-activity"))
        for (domain in listOf(":core-data-feedstate", ":core-data-auth", ":core-data-moderation", ":core-data-recording")) {
            assertNotNull(boundaryViolation(domain, ":core-data-activity"))
            assertNull(boundaryViolation(":core-data-activity", domain))
        }
        assertNull(boundaryViolation(":core-data-activity", ":core-data-base"))
        assertNull(boundaryViolation(":core-data", ":core-data-activity"))
        assertNull(boundaryViolation(":feature-login-presenter", ":core-data-activity"))
        assertNotNull(boundaryViolation(":feature-login-api", ":core-data-activity"))
        assertNotNull(boundaryViolation(":ui-designsystem", ":core-data-activity"))
    }

    @Test
    fun `the feed domain sits on activity and under the rest`() {
        assertNotNull(boundaryViolation(":core-data-feed", ":core-data"))
        val below = listOf(":core-data-base", ":core-data-feedstate", ":core-data-auth", ":core-data-moderation", ":core-data-recording")
        for (module in below + ":core-data-activity") {
            assertNotNull(boundaryViolation(module, ":core-data-feed"))
            assertNull(boundaryViolation(":core-data-feed", module))
        }
        assertNull(boundaryViolation(":core-data", ":core-data-feed"))
        assertNull(boundaryViolation(":feature-login-presenter", ":core-data-feed"))
        assertNotNull(boundaryViolation(":feature-login-api", ":core-data-feed"))
        assertNotNull(boundaryViolation(":ui-designsystem", ":core-data-feed"))
    }

    @Test
    fun `the profile domain sits on feed and activity and under the rest`() {
        assertNotNull(boundaryViolation(":core-data-profile", ":core-data"))
        val below =
            listOf(
                ":core-data-base",
                ":core-data-feedstate",
                ":core-data-auth",
                ":core-data-moderation",
                ":core-data-recording",
                ":core-data-activity",
                ":core-data-feed",
            )
        for (module in below) {
            assertNotNull(boundaryViolation(module, ":core-data-profile"))
            assertNull(boundaryViolation(":core-data-profile", module))
        }
        assertNull(boundaryViolation(":core-data", ":core-data-profile"))
        assertNull(boundaryViolation(":feature-login-presenter", ":core-data-profile"))
        assertNotNull(boundaryViolation(":feature-login-api", ":core-data-profile"))
        assertNotNull(boundaryViolation(":ui-designsystem", ":core-data-profile"))
    }

    @Test
    fun `the top-layer domains sit on the rest, units beneath the other nine`() {
        val top =
            listOf(
                ":core-data-amenities",
                ":core-data-clubs",
                ":core-data-sites",
                ":core-data-export",
                ":core-data-gear",
                ":core-data-importsave",
                ":core-data-invites",
                ":core-data-segments",
                ":core-data-sport",
            )
        val below =
            listOf(
                ":core-data-base",
                ":core-data-feedstate",
                ":core-data-auth",
                ":core-data-moderation",
                ":core-data-recording",
                ":core-data-activity",
                ":core-data-feed",
                ":core-data-profile",
            )
        for (module in top + ":core-data-units") {
            assertNotNull(boundaryViolation(module, ":core-data"))
            assertNull(boundaryViolation(":core-data", module))
            assertNull(boundaryViolation(":feature-club-presenter", module))
            assertNotNull(boundaryViolation(":feature-club-api", module))
            assertNotNull(boundaryViolation(":ui-designsystem", module))
            for (lower in below) {
                assertNotNull(boundaryViolation(lower, module))
                assertNull(boundaryViolation(module, lower))
            }
        }
        for (module in top) {
            assertNull(boundaryViolation(module, ":core-data-units"))
            assertNotNull(boundaryViolation(":core-data-units", module))
            for (sibling in top - module) assertNotNull(boundaryViolation(module, sibling))
        }
    }

    @Test
    fun `the pure models depend only on the lexicon, file readers and locations`() {
        assertNull(boundaryViolation(":core-model", ":core-coroutines"))
        assertNull(boundaryViolation(":core-model", ":core-lexicon"))
        assertNull(boundaryViolation(":core-model", ":core-activityfile"))
        assertNull(boundaryViolation(":core-model", ":core-location"))
        assertNotNull(boundaryViolation(":core-model", ":core-data"))
        assertNotNull(boundaryViolation(":core-model", ":core-atproto"))
        assertNotNull(boundaryViolation(":core-model", ":core-sensors"))
        assertNull(boundaryViolation(":core-data", ":core-model"))
    }

    @Test
    fun `the upstream modules depend only on each other, a dependency-free helper and the lexicon tooling`() {
        assertNull(boundaryViolation(":core-atproto", ":core-lexicon-atproto"))
        assertNull(boundaryViolation(":core-lexicon-atproto", ":core-atproto"))
        assertNull(boundaryViolation(":core-atproto", ":core-coroutines"))
        assertNull(boundaryViolation(":core-lexicon-atproto", ":tools-lexicon"))
        assertNotNull(boundaryViolation(":core-atproto", ":core-lexicon"))
        assertNotNull(boundaryViolation(":core-lexicon-atproto", ":core-lexicon"))
        assertNotNull(boundaryViolation(":core-atproto", ":core-model"))
        assertNotNull(boundaryViolation(":core-atproto", ":core-data-base"))
        assertNotNull(boundaryViolation(":core-lexicon-atproto", ":core-location"))
        assertNull(boundaryViolation(":core-lexicon", ":core-lexicon-atproto"))
        assertNull(boundaryViolation(":core-data-base", ":core-atproto"))
    }

    @Test
    fun `the pure models take no storage, network or injection library`() {
        assertNotNull(libraryViolation(":core-model", "androidx.room:room-runtime"))
        assertNotNull(libraryViolation(":core-model", "androidx.room3:room3-runtime"))
        assertNotNull(libraryViolation(":core-model", "androidx.sqlite:sqlite-bundled"))
        assertNotNull(libraryViolation(":core-model", "io.ktor:ktor-client-core"))
        assertNotNull(libraryViolation(":core-model", "dev.zacsweers.metro:runtime"))
        assertNull(libraryViolation(":core-model", "androidx.compose.runtime:runtime-annotation"))
        assertNull(libraryViolation(":core-data", "androidx.room:room-runtime"))
    }

    @Test
    fun `the presenter host sees only contracts and core`() {
        assertNull(boundaryViolation(":app-host", ":app-common-api"))
        assertNull(boundaryViolation(":app-host", ":feature-feed-api"))
        assertNull(boundaryViolation(":app-host", ":core-data"))
        assertNotNull(boundaryViolation(":app-host", ":feature-feed-ui"))
        assertNotNull(boundaryViolation(":app-host", ":ui-designsystem"))
        assertNotNull(boundaryViolation(":app-host", ":ui-resources"))
        assertNotNull(boundaryViolation(":app-host", ":feature-feed-presenter"))
        assertNotNull(boundaryViolation(":app-host", ":app-common-presenter"))
        assertNotNull(boundaryViolation(":app-host", ":app-common-presenter-testing"))
        assertNull(boundaryViolation(":composeApp", ":app-host"))
        assertNull(boundaryViolation(":app-host", ":app-links"))
    }

    @Test
    fun `the link module sees only contracts and core`() {
        assertNull(boundaryViolation(":app-links", ":app-common-api"))
        assertNull(boundaryViolation(":app-links", ":feature-segment-api"))
        assertNull(boundaryViolation(":app-links", ":core-lexicon"))
        assertNotNull(boundaryViolation(":app-links", ":feature-segment-presenter"))
        assertNotNull(boundaryViolation(":app-links", ":feature-segment-ui"))
        assertNotNull(boundaryViolation(":app-links", ":app-common-presenter"))
        assertNotNull(boundaryViolation(":app-links", ":app-host"))
    }

    @Test
    fun `a feature's own modules and the shared ones are allowed`() {
        assertNull(boundaryViolation(":feature-search-presenter", ":feature-search-api"))
        assertNull(boundaryViolation(":feature-search-presenter", ":app-common-presenter"))
        assertNull(boundaryViolation(":feature-search-presenter", ":app-common-presenter-testing"))
        assertNull(boundaryViolation(":feature-search-ui", ":feature-search-api"))
        assertNull(boundaryViolation(":feature-search-ui", ":app-common-ui"))
        assertNull(boundaryViolation(":feature-search-ui", ":app-fixtures"))
        assertNull(boundaryViolation(":composeApp", ":feature-search-presenter"))
        assertNull(boundaryViolation(":composeApp", ":feature-search-ui"))
        // The iOS graph's module aggregates every presenter's factories.
        assertNull(boundaryViolation(":app-graph", ":feature-search-presenter"))
        assertNull(boundaryViolation(":androidApp", ":feature-search-ui"))
    }

    @Test
    fun `feature names may contain hyphens`() {
        assertEquals("gear-list", featureOf(":feature-gear-list-presenter"))
        assertEquals("search", featureOf(":feature-search-api"))
        assertNull(featureOf(":app-common-ui"))
    }

    private val projectDir: File by lazy {
        createTempDirectory("module-boundaries").toFile().apply {
            resolve("settings.gradle.kts")
                .writeText(
                    """
                    rootProject.name = "module-boundaries-test"
                    dependencyResolutionManagement { repositories { mavenCentral() } }
                    include(
                        ":feature-x-api", ":feature-x-presenter", ":feature-x-ui", ":core-model", ":core-data", ":core-atproto", ":core-lexicon",
                    )
                    """
                        .trimIndent(),
                )
            resolve("gradle").mkdirs()
            resolve("gradle/libs.versions.toml")
                .writeText(
                    """
                    [libraries]
                    compose-rules-detekt = { module = "io.nlopez.compose.rules:detekt", version = "$composeRulesVersion" }
                    """
                        .trimIndent(),
                )
            addDetektConfig()
            addDetektRulesStub()
            module("feature-x-api", dependsOn = emptyList())
            module("feature-x-ui", dependsOn = listOf(":feature-x-api"))
            // Gradle refuses an included project without a directory; the tests that need these give them a build script.
            resolve("feature-x-presenter").mkdirs()
            resolve("core-model").mkdirs()
            resolve("core-data").mkdirs()
            resolve("core-atproto").mkdirs()
            resolve("core-lexicon").mkdirs()
        }
    }

    /** A module with `activitytracker.quality` and a plain `implementation` configuration holding [dependsOn] and [libraries]. */
    private fun File.module(name: String, dependsOn: List<String>, libraries: List<String> = emptyList()) {
        resolve(name).mkdirs()
        resolve("$name/build.gradle.kts")
            .writeText(
                """
                plugins {
                    base
                    id("activitytracker.quality")
                }

                val implementation = configurations.create("implementation")
                dependencies {
                ${dependsOn.joinToString("\n") { "    implementation(project(\"$it\"))" }}
                ${libraries.joinToString("\n") { "    implementation(\"$it\")" }}
                }
                """
                    .trimIndent(),
            )
    }

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    @Test
    fun `check fails naming both modules when a presenter depends on a UI module`() {
        projectDir.module("feature-x-presenter", dependsOn = listOf(":feature-x-api", ":feature-x-ui"))

        val result = runner(":feature-x-presenter:$CHECK_MODULE_BOUNDARIES_TASK_NAME").buildAndFail()

        assertContains(result.output, ":feature-x-presenter -> :feature-x-ui: presenter modules never depend on UI modules")
    }

    @Test
    fun `check fails naming both modules when an API module depends on the data layer`() {
        projectDir.module("core-data", dependsOn = emptyList())
        projectDir.module("feature-x-api", dependsOn = listOf(":core-data"))

        val result = runner(":feature-x-api:$CHECK_MODULE_BOUNDARIES_TASK_NAME").buildAndFail()

        assertContains(result.output, ":feature-x-api -> :core-data: API modules never depend on the data layer")
    }

    @Test
    fun `check fails naming both modules when the atproto client depends on our lexicons`() {
        projectDir.module("core-lexicon", dependsOn = emptyList())
        projectDir.module("core-atproto", dependsOn = listOf(":core-lexicon"))

        val result = runner(":core-atproto:$CHECK_MODULE_BOUNDARIES_TASK_NAME").buildAndFail()

        assertContains(result.output, ":core-atproto -> :core-lexicon: :core-atproto holds no app code")
    }

    @Test
    fun `check fails naming the module and the library when the pure models take a database`() {
        projectDir.module("core-model", dependsOn = emptyList(), libraries = listOf("androidx.room:room-runtime:3.0.0"))

        val result = runner(":core-model:$CHECK_MODULE_BOUNDARIES_TASK_NAME").buildAndFail()

        assertContains(result.output, ":core-model -> androidx.room:room-runtime: :core-model holds no storage")
    }

    @Test
    fun `check passes the pure models with plain libraries`() {
        projectDir.module("core-model", dependsOn = emptyList(), libraries = listOf("androidx.compose.runtime:runtime-annotation:1.0.0"))

        val result = runner(":core-model:$CHECK_MODULE_BOUNDARIES_TASK_NAME").build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":core-model:$CHECK_MODULE_BOUNDARIES_TASK_NAME")?.outcome)
    }

    @Test
    fun `check passes allowed dependencies`() {
        projectDir.module("feature-x-presenter", dependsOn = listOf(":feature-x-api"))

        val result =
            runner(":feature-x-presenter:$CHECK_MODULE_BOUNDARIES_TASK_NAME", ":feature-x-ui:$CHECK_MODULE_BOUNDARIES_TASK_NAME").build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":feature-x-presenter:$CHECK_MODULE_BOUNDARIES_TASK_NAME")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":feature-x-ui:$CHECK_MODULE_BOUNDARIES_TASK_NAME")?.outcome)
    }

    @Test
    fun `check runs the module boundaries check`() {
        projectDir.module("feature-x-presenter", dependsOn = listOf(":feature-x-api"))

        val result = runner(":feature-x-presenter:check", "--dry-run").build()

        assertContains(result.output, ":feature-x-presenter:$CHECK_MODULE_BOUNDARIES_TASK_NAME SKIPPED")
    }

    private fun runner(vararg tasks: String): GradleRunner =
        GradleRunner.create().withProjectDir(projectDir).withPluginClasspath().withArguments(*tasks, "--configuration-cache")
}
