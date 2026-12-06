package io.github.solcott.activitytracker.tools.lexicon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
}
