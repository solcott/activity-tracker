package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals

class UseTestH2Test {
    private val rule = UseTestH2(Config.empty)

    private fun findings(body: String, file: String = "BlocksTest.kt") =
        rule.lint(compileContentForTest("package io.github.solcott.activitytracker.appview\n\n$body", file)).size

    @Test
    fun allowsADatabaseHeldAsARule() {
        assertEquals(
            0,
            findings(
                """
                class BlocksTest {
                    @get:Rule val h2 = TestH2()
                    @get:Rule val empty = TestH2(migrated = false)
                    private val db = h2.db
                }
                """
                    .trimIndent(),
            ),
        )
    }

    @Test
    fun flagsATestH2ThatIsNoRule() {
        assertEquals(1, findings("class BlocksTest { private val h2 = TestH2() }"))
        assertEquals(1, findings("fun test() { val db = TestH2().db }"))
        assertEquals(1, findings("class BlocksTest { @get:Rule val db = TestH2().db }"))
    }

    @Test
    fun flagsADatabaseOpenedAnotherWay() {
        assertEquals(1, findings("val source = JdbcDataSource()"))
        assertEquals(1, findings("val db = Database.connect(\"jdbc:h2:mem:blocks;MODE=PostgreSQL\")"))
        assertEquals(1, findings("val db = Database.connect(\"jdbc:h2:mem:\${UUID.randomUUID()}\")"))
    }

    @Test
    fun allowsAnUnreachableServersUrlAndTestH2Itself() {
        assertEquals(0, findings("val db = Database.connect(\"jdbc:h2:tcp://127.0.0.1:1/nothing\")"))
        assertEquals(0, findings("val source = JdbcDataSource().apply { setURL(\"jdbc:h2:mem:x\") }", "TestH2.kt"))
    }
}
