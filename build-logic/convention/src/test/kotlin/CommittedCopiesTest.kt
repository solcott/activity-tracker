import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The comparison every committed-copy check makes (CheckCommittedCopy, CheckIosResources). */
class CommittedCopiesTest {
    private val dir: File = createTempDirectory("committed-copies").toFile()

    @AfterTest fun cleanUp() = dir.deleteRecursively().let {}

    private fun file(name: String, text: String? = null) = dir.resolve(name).apply { text?.let(::writeText) }

    @Test
    fun `a copy matches its generated text, line endings aside`() {
        assertEquals(emptyList(), differingCopies(mapOf(file("same", "a\nb\n") to "a\nb\n", file("crlf", "a\r\nb\r\n") to "a\nb\n")))
    }

    @Test
    fun `a missing or changed copy differs`() {
        val missing = file("missing")
        val changed = file("changed", "a\n")
        assertEquals(listOf(missing, changed), differingCopies(mapOf(missing to "a\n", changed to "b\n")))
    }
}
