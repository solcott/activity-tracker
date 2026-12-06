package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.TestConfig
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NameGeneratedLexiconArgumentsTest {
    private val rule = NameGeneratedLexiconArguments(TestConfig("packages" to listOf("io.github.x.gen")))

    private fun lint(code: String) =
        rule.lint(compileContentForTest(code.trimIndent(), Path.of("/repo/core/data/src/commonMain/kotlin/io/github/x/Code.kt")))

    @Test
    fun flagsASecondPositionalArgumentToAGeneratedType() {
        val findings =
            lint(
                """
                package io.github.x

                import io.github.x.gen.AboutRecord
                import io.github.x.gen.UpdateSubject

                val a = AboutRecord("name", "about")
                val b = UpdateSubject.Input("subject", "resolved", note = "n")
                """,
            )
        assertEquals(2, findings.size)
        assertTrue(findings.first().message.contains("name every argument after the first"))
    }

    @Test
    fun allowsOnePositionalArgumentNamedOnesAndOtherPackages() {
        val findings =
            lint(
                """
                package io.github.x

                import io.github.x.gen.AboutRecord
                import io.github.x.gen.UpdateSubject
                import io.github.x.other.Thing

                val a = AboutRecord("name", description = "about")
                val b = UpdateSubject.Input(subject = "s", status = "resolved")
                val c = Thing("a", "b")
                val d = Local("a", "b")
                val e = listOf("a", "b")
                """,
            )
        assertEquals(0, findings.size)
    }

    @Test
    fun checksCallsInAGeneratedPackageWithoutAnImport() {
        val findings =
            rule.lint(
                compileContentForTest(
                    """
                    package io.github.x.gen

                    val a = AboutRecord("name", "about")
                    """
                        .trimIndent(),
                    Path.of("/repo/core/lexicon/src/commonMain/kotlin/io/github/x/gen/Helpers.kt"),
                ),
            )
        assertEquals(1, findings.size)
    }

    @Test
    fun checksListedTypesInASharedPackage() {
        val findings =
            NameGeneratedLexiconArguments(TestConfig("types" to listOf("io.github.x.app.FollowRecord")))
                .lint(
                    compileContentForTest(
                        """
                        package io.github.x

                        import io.github.x.app.FollowRecord
                        import io.github.x.app.ProfileRecord

                        val a = FollowRecord("subject", "at")
                        val b = ProfileRecord("name", "about")
                        """
                            .trimIndent(),
                        Path.of("/repo/core/data/src/commonMain/kotlin/io/github/x/Code.kt"),
                    ),
                )
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.startsWith("FollowRecord"))
    }

    @Test
    fun doesNothingWithoutConfiguredPackages() {
        val findings =
            NameGeneratedLexiconArguments(Config.empty)
                .lint(
                    compileContentForTest(
                        """
                        package io.github.x.gen

                        val a = AboutRecord("name", "about")
                        """
                            .trimIndent(),
                        Path.of("/repo/x/src/commonMain/kotlin/A.kt"),
                    ),
                )
        assertEquals(0, findings.size)
    }
}
