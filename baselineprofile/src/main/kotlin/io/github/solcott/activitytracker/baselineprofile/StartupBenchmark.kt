package io.github.solcott.activitytracker.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start into the feed with no ahead-of-time compilation and with the Baseline Profile, the difference the profile makes, on the
 * minified `benchmarkRelease` with the local stack up: `./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
 * -Pandroid.testInstrumentationRunnerArguments.class=io.github.solcott.activitytracker.baselineprofile.StartupBenchmark`. On an emulator,
 * which Macrobenchmark refuses unless told, add `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`
 * and read only the difference between the two. Its time to full display runs to the loaded feed, which the feed reports
 * (`ReportDrawnWhen`); time to initial display is only the first frame.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun startupWithoutProfile() = startup(CompilationMode.None())

    @Test fun startupWithProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun startup(compilationMode: CompilationMode) =
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            // Resetting compilation reinstalls the app, signing it out: sign in before the process is killed for the cold start.
            setupBlock = { startToFeed() },
        ) {
            startToFeed()
        }
}

private const val ITERATIONS = 10
