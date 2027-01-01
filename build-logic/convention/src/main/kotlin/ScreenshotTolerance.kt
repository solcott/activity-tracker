import java.io.File
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.w3c.dom.Element

/**
 * Lets the screenshot suite [taskName] compare references recorded on another kind of machine: with `-P<property>=<levels>` (CI, on Linux
 * against a Mac's), a screenshot its exact comparison failed passes when no more than [maxDifferentPixels] of its pixels differ by more
 * than that many of a colour channel's 255 levels. Layoutlib rounds blended colours differently on each processor, by a level or two that
 * no one can see but over up to a sixth of an image, which the suite's own threshold, a share of pixels differing at all, can't tell from a
 * change.
 *
 * Every other failure still fails the task: another size, no reference, a preview that doesn't render. Each failed screenshot's new image,
 * reference and difference are copied to `build/reports/screenshot-failures`, since the suite's HTML report only names them. Without the
 * property nothing changes: the comparison is exact.
 */
fun Project.tolerateRendererRounding(taskName: String, property: String, maxDifferentPixels: Double) {
    val levels = providers.gradleProperty(property).map(String::toInt)
    if (!levels.isPresent) return
    val tolerance = levels.get()
    val root = isolated.rootProject.projectDirectory.asFile
    val results = layout.buildDirectory.dir("intermediates/debug/$taskName/results")
    val failures = layout.buildDirectory.dir("reports/screenshot-failures")
    tasks
        .withType(Test::class.java)
        .named { it == taskName }
        .configureEach {
            ignoreFailures = true
            doFirst {
                results.get().asFile.deleteRecursively()
                failures.get().asFile.deleteRecursively()
            }
            doLast {
                val outcome = judgeScreenshots(results.get().asFile, root, tolerance, maxDifferentPixels)
                outcome.failed.forEach { it.copyImagesTo(failures.get().asFile, results.get().asFile) }
                logger.lifecycle("${outcome.total} screenshots, ${outcome.tolerated} within $tolerance levels of their reference")
                if (outcome.total == 0) throw GradleException("$taskName wrote no results in ${results.get().asFile}")
                if (outcome.failed.isNotEmpty()) {
                    throw GradleException(
                        outcome.failed.joinToString(
                            "\n",
                            "${outcome.failed.size} screenshots failed:\n",
                            "\nSee ${failures.get().asFile}",
                        ) {
                            "  ${it.name}: ${it.reason}"
                        },
                    )
                }
            }
        }
}

internal class FailedScreenshot(val name: String, val reason: String, val reference: File?, val rendered: File?) {
    fun copyImagesTo(dir: File, results: File) {
        val image = rendered?.takeIf(File::isFile) ?: return
        val target = dir.resolve(image.nameWithoutExtension)
        image.copyTo(target.resolve("new.png"), overwrite = true)
        reference?.takeIf(File::isFile)?.copyTo(target.resolve("reference.png"), overwrite = true)
        val difference = results.resolve("diffs").resolve(image.relativeTo(results.resolve("rendered")).path)
        if (difference.isFile) difference.copyTo(target.resolve("difference.png"), overwrite = true)
    }
}

internal class ScreenshotOutcome(val total: Int, val tolerated: Int, val failed: List<FailedScreenshot>)

/** Reads the suite's JUnit XML in [results], whose image paths are relative to [root], and compares each failed screenshot again. */
internal fun judgeScreenshots(results: File, root: File, levels: Int, maxDifferentPixels: Double): ScreenshotOutcome {
    val cases =
        results
            .listFiles { file -> file.name.startsWith("TEST-") && file.extension == "xml" }
            .orEmpty()
            .sorted()
            .flatMap { file ->
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).elements("testcase")
            }
    var tolerated = 0
    val failed = cases.mapNotNull { case ->
        val failure = (case.elements("failure") + case.elements("error")).firstOrNull() ?: return@mapNotNull null
        val properties = case.elements("property").associate { it.getAttribute("name") to it.getAttribute("value") }
        val reference = properties["PreviewScreenshot.refImagePath"]?.let(root::resolve)
        val rendered = properties["PreviewScreenshot.newImagePath"]?.let(root::resolve)
        val compared = "ImageComparisonAssertionError" in failure.getAttribute("type") + failure.textContent
        val reason =
            if (compared && reference?.isFile == true && rendered?.isFile == true) {
                visibleDifference(reference, rendered, levels, maxDifferentPixels)
            } else {
                failure.getAttribute("message").ifEmpty { failure.textContent }.lineSequence().first()
            }
        if (reason == null) tolerated++
        reason?.let { FailedScreenshot(case.getAttribute("name"), it, reference, rendered) }
    }
    return ScreenshotOutcome(cases.size, tolerated, failed)
}

/** What tells [rendered] from [reference] beyond [levels] a channel, or null when too few pixels do. */
internal fun visibleDifference(reference: File, rendered: File, levels: Int, maxDifferentPixels: Double): String? {
    val a = ImageIO.read(reference)
    val b = ImageIO.read(rendered)
    if (a.width != b.width || a.height != b.height) return "is ${b.width}x${b.height}, its reference ${a.width}x${a.height}"
    val before = a.getRGB(0, 0, a.width, a.height, null, 0, a.width)
    val after = b.getRGB(0, 0, b.width, b.height, null, 0, b.width)
    val different =
        before.indices.count { i ->
            before[i] != after[i] && CHANNELS.any { abs((before[i] ushr it and 0xff) - (after[i] ushr it and 0xff)) > levels }
        }
    val share = different.toDouble() / before.size
    return if (share > maxDifferentPixels) "%.3f%% of its pixels differ by more than %d levels".format(share * 100, levels) else null
}

private val CHANNELS = listOf(0, 8, 16, 24)

private fun org.w3c.dom.Node.elements(tag: String): List<Element> {
    val nodes = if (this is Element) getElementsByTagName(tag) else (this as org.w3c.dom.Document).getElementsByTagName(tag)
    return List(nodes.length) { nodes.item(it) as Element }
}
