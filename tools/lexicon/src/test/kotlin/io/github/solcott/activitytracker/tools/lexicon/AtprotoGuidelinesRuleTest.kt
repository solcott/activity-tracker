package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `.agents/rules/atproto-guidelines.md` (dev/atproto-guidelines): the checks it names exist, and the guides it links are watched. */
class AtprotoGuidelinesRuleTest {
    private val root = File("../..").canonicalFile

    private data class Row(val guideline: String, val enforcedBy: String, val guide: String)

    private val rows =
        root
            .resolve(".agents/rules/atproto-guidelines.md")
            .readLines()
            .filter { it.startsWith("| ") }
            .drop(1)
            .map { line ->
                val cells = line.trim().trim('|').split(" | ").map { it.trim() }
                assertEquals(COLUMNS, cells.size, line)
                Row(cells[0], cells[2], cells[3])
            }

    @Test
    fun everyGuidelineTheSpecNamesHasARow() {
        val topics =
            setOf(
                "Sign-in",
                "Names and DIDs",
                "Permissions",
                "Lexicon reuse",
                "Open data",
                "Edits, deletes and accounts",
                "Alt text",
                "Contrast and keyboard",
                "Moderation",
                "AI preference",
            )
        assertEquals(emptySet(), topics - rows.map { it.guideline }.toSet())
    }

    @Test
    fun everyCheckItNamesExists() {
        val checks = checks()
        for (row in rows) {
            val named = NAME.findAll(row.enforcedBy).map { it.groupValues[1] }.toList()
            assertTrue(named.isNotEmpty() || "review" in row.enforcedBy, "${row.guideline} says neither a check nor review")
            assertEquals(
                emptyList(),
                named.filterNot { it in checks || it in NOT_CHECKS },
                "${row.guideline} names checks that don't exist",
            )
        }
    }

    @Test
    fun everyGuideItLinksIsWatched() {
        val manifest = root.resolve("lexicons/upstream.json").readText()
        for (row in rows) {
            val guides = GUIDE.findAll(row.guide).map { it.value }.toList()
            assertTrue(guides.isNotEmpty(), "${row.guideline} links no guide")
            assertEquals(emptyList(), guides.filterNot { """"url": "$it"""" in manifest }, "guides with no entry in lexicons/upstream.json")
        }
    }

    /** Every test class, detekt rule and SwiftLint custom rule, by name. */
    private fun checks(): Set<String> {
        val kotlin =
            root
                .walkTopDown()
                .onEnter { it == root || (!it.name.startsWith(".") && it.name !in setOf("build", "node_modules")) }
                .filter { it.name.endsWith("Test.kt") || (it.extension == "kt" && "detekt-rules/src/main" in it.invariantSeparatorsPath) }
                .map { it.nameWithoutExtension }
        val swift = SWIFT_RULE.findAll(root.resolve("iosApp/.swiftlint.yml").readText()).map { it.groupValues[1] }
        return (kotlin + swift).toSet()
    }

    private companion object {
        const val COLUMNS = 4

        /** Code the "enforced by" column mentions that isn't a check. */
        val NOT_CHECKS = setOf("deleteActor", "contentDescription", "shownName")
        val NAME = Regex("`([^`]+)`")
        val GUIDE = Regex("""https://atproto\.com/guides/[a-z-]+""")
        val SWIFT_RULE = Regex("""^ {2}([a-z_]+):$""", RegexOption.MULTILINE)
    }
}
