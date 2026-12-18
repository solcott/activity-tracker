package io.github.solcott.activitytracker.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame times from a cold start through the feed's first scroll, without and with the Baseline Profile: where the profile pays off, since
 * the first frame [StartupBenchmark] times comes before the feed composes. Run as [StartupBenchmark] is, with this class.
 */
@RunWith(AndroidJUnit4::class)
class FeedScrollBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun scrollWithoutProfile() = scroll(CompilationMode.None())

    @Test fun scrollWithProfile() = scroll(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun scroll(compilationMode: CompilationMode) =
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = SCROLL_ITERATIONS,
            // Resetting compilation reinstalls the app, signing it out: sign in before the process is killed for the cold start.
            setupBlock = { startToFeed() },
        ) {
            startToFeed()
            scrollFeed()
        }
}

private const val SCROLL_ITERATIONS = 5
