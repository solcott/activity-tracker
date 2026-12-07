package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoListRemoveFirstLastTest {
    private val rule = NoListRemoveFirstLast(Config.empty)

    @Test
    fun flagsRemoveFirstAndLastOnAList() {
        // XmlWalk's path did this: the GPX import failed on Android below API 35 with NoSuchMethodError.
        val code =
            """
            fun walk(names: MutableList<String>) {
                val path = mutableListOf<String>()
                path.removeLast()
                names.removeFirst()
            }
            """
                .trimIndent()
        val findings = rule.lint(compileContentForTest(code, "XmlWalk.kt"))
        assertEquals(2, findings.size)
        assertTrue(findings.first().message.contains("removeAt(lastIndex)"))
        assertTrue(findings.last().message.contains("removeAt(0)"))
    }

    @Test
    fun allowsArrayDequesAndRemoveAt() {
        val code =
            """
            class Walk(private val queue: ArrayDeque<Int>) {
                private val searches = mutableMapOf<String, ArrayDeque<Long>>()

                fun run(points: List<Int>) {
                    val stack = ArrayDeque<Int>().apply { add(0) }
                    val texts: ArrayDeque<StringBuilder> = ArrayDeque()
                    val recent = searches.getOrPut("a") { ArrayDeque() }
                    val path = mutableListOf<String>()
                    stack.removeLast()
                    texts.removeFirst()
                    queue.removeFirst()
                    recent.removeFirst()
                    path.removeAt(path.lastIndex)
                    path.removeLastOrNull()
                }
            }
            """
                .trimIndent()
        assertEquals(emptyList(), rule.lint(compileContentForTest(code, "Walk.kt")))
    }
}
