import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What CI's screenshot comparison lets through and what still fails it (dev/screenshot-tests). */
class ScreenshotToleranceTest {
    private val dir: File = createTempDirectory("screenshot-tolerance").toFile()
    private val results = dir.resolve("results")

    @AfterTest fun cleanUp() = dir.deleteRecursively().let {}

    /** 100x100 of [grey], with the first [changed] pixels [changedTo]. */
    private fun image(path: String, grey: Int, changed: Int = 0, changedTo: Int = grey, width: Int = 100) =
        dir.resolve(path).also { file ->
            file.parentFile.mkdirs()
            val image = BufferedImage(width, 100, BufferedImage.TYPE_INT_ARGB)
            repeat(width * 100) { i ->
                val level = if (i < changed) changedTo else grey
                image.setRGB(i % width, i / width, (0xff shl 24) or (level shl 16) or (level shl 8) or level)
            }
            ImageIO.write(image, "png", file)
        }

    private fun failedComparison(name: String) =
        case(name, """<failure message="Image does not match." type="$ASSERTION">$ASSERTION</failure>""")

    private fun case(name: String, failure: String) =
        """<testcase name="$name"><properties>
            <property name="PreviewScreenshot.refImagePath" value="reference/$name.png"/>
            <property name="PreviewScreenshot.newImagePath" value="results/rendered/$name.png"/>
        </properties>$failure</testcase>"""

    private fun judge(vararg cases: String): ScreenshotOutcome {
        results.mkdirs()
        results.resolve("TEST-A.xml").writeText("<testsuite>${cases.joinToString("")}</testsuite>")
        return judgeScreenshots(results, dir, levels = 4, maxDifferentPixels = 0.0001)
    }

    @Test
    fun `a whole image a few levels off passes`() {
        image("reference/a.png", grey = 100)
        image("results/rendered/a.png", grey = 104)
        val outcome = judge(failedComparison("a"), case("b", ""))
        assertEquals(listOf(2, 1, 0), listOf(outcome.total, outcome.tolerated, outcome.failed.size))
    }

    @Test
    fun `a colour further off, a few changed pixels and another size fail`() {
        image("reference/colour.png", grey = 100)
        image("results/rendered/colour.png", grey = 105)
        image("reference/pixels.png", grey = 100)
        image("results/rendered/pixels.png", grey = 100, changed = 2, changedTo = 0)
        image("reference/size.png", grey = 100)
        image("results/rendered/size.png", grey = 100, width = 101)
        val outcome = judge(failedComparison("colour"), failedComparison("pixels"), failedComparison("size"))
        assertEquals(listOf("colour", "pixels", "size"), outcome.failed.map { it.name })
    }

    @Test
    fun `a missing reference and a preview that doesn't render fail`() {
        image("results/rendered/new.png", grey = 100)
        val outcome =
            judge(
                case("new", """<failure message="Reference image file does not exist" type="ScreenshotImageNotFoundException"/>"""),
                case("broken", """<error message="boom" type="ScreenshotRenderException"/>"""),
            )
        assertEquals(listOf("Reference image file does not exist", "boom"), outcome.failed.map { it.reason })
    }

    @Test
    fun `a failure keeps its images, without a reference when it has none`() {
        image("reference/a.png", grey = 100)
        image("results/rendered/a.png", grey = 200)
        image("results/diffs/a.png", grey = 50)
        image("results/rendered/new.png", grey = 100)
        val kept = dir.resolve("kept")
        judge(failedComparison("a"), case("new", """<failure message="none" type="X"/>""")).failed.forEach {
            it.copyImagesTo(kept, results)
        }
        assertEquals(setOf("new.png", "reference.png", "difference.png"), kept.resolve("a").list().orEmpty().toSet())
        assertTrue(kept.resolve("new/new.png").isFile)
        assertFalse(kept.resolve("new/reference.png").exists())
    }

    @Test fun `no results are no screenshots`() = assertEquals(0, judgeScreenshots(dir.resolve("none"), dir, 4, 0.0001).total)

    private companion object {
        const val ASSERTION = "com.android.tools.screenshot.ImageComparisonAssertionError"
    }
}
