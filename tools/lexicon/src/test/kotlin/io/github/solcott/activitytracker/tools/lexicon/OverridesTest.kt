package io.github.solcott.activitytracker.tools.lexicon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverridesTest {
    @Test
    fun `an entry without a reason is refused`() {
        val error =
            assertFailsWith<IllegalArgumentException> {
                Overrides.parse("""{"defs": {"com.example.thing": {"fields": {"size": {"long": true}}}}}""")
            }
        assertTrue("com.example.thing.size" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a def's own flag needs a reason, its fields alone don't`() {
        assertFailsWith<IllegalArgumentException> { Overrides.parse("""{"defs": {"com.example.thing": {"exclude": true}}}""") }
        Overrides.parse("""{"defs": {"com.example.thing": {"fields": {"size": {"long": true, "reason": "Bytes."}}}}}""")
    }

    @Test
    fun `the longest namespace prefix names the package`() {
        val overrides =
            Overrides.parse("""{"packages": {"com.example": "a", "com.example.deep": "b"}, "generated": ["com.example.deep"]}""")

        assertEquals("a", overrides.packageOf("com.example.thing"))
        assertEquals("b", overrides.packageOf("com.example.deep.thing"))
        assertEquals(null, overrides.packageOf("org.other.thing"))
        assertTrue(overrides.isGenerated("com.example.deep.thing"))
    }

    private val upstream =
        Overrides.parse(
            """{"packages": {"com.example": "up"}, "generated": ["com.example.gen"], "external": {"com.example.ref": "up.Ref"}}""",
            "upstream.json",
        )

    @Test
    fun `joined overrides know a dependency's namespaces but own only theirs`() {
        val ours =
            Overrides.parse("""{"packages": {"org.ours": "ours"}, "generated": ["org.ours"]}""", "ours.json")
                .withDependencies(listOf(upstream))

        assertTrue(ours.owns("org.ours.thing"))
        assertFalse(ours.owns("com.example.gen.thing"))
        assertEquals("up", ours.packageOf("com.example.gen.thing"))
        assertTrue(ours.isGenerated("com.example.gen.thing"))
        assertEquals(setOf("ours"), ours.ownedGeneratedPackages())
        assertEquals("up.Ref", ours.external["com.example.ref"])
    }

    @Test
    fun `an override declared in a dependency's file is refused, naming the file`() {
        val ours =
            Overrides.parse(
                """{"packages": {"org.ours": "ours"}, "defs": {"com.example.thing": {"exclude": true, "reason": "Not read."}}}""",
                "ours.json",
            )

        val error = assertFailsWith<IllegalArgumentException> { ours.withDependencies(listOf(upstream)) }
        assertTrue("ours.json: com.example.thing is in com.example, which another file owns" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a generated namespace or external type in the wrong file is refused`() {
        val ours =
            Overrides.parse(
                """{"packages": {"org.ours": "ours"}, "generated": ["com.example.gen"], "external": {"net.nowhere.ref": "x.Ref"}}""",
                "ours.json",
            )

        val error = assertFailsWith<IllegalArgumentException> { ours.withDependencies(listOf(upstream)) }
        assertTrue("ours.json: com.example.gen is in com.example, which another file owns" in error.message.orEmpty(), error.message)
        assertTrue("ours.json: net.nowhere.ref is in no file's namespace" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a namespace two files claim is refused`() {
        val ours = Overrides.parse("""{"packages": {"com.example": "ours"}}""", "ours.json")

        val error = assertFailsWith<IllegalArgumentException> { ours.withDependencies(listOf(upstream)) }
        assertTrue("com.example" in error.message.orEmpty(), error.message)
    }
}
