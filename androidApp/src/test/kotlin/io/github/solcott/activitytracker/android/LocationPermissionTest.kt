package io.github.solcott.activitytracker.android

import android.Manifest
import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import io.github.solcott.activitytracker.app.record.rememberCanAskForLocation
import io.github.solcott.activitytracker.app.record.rememberLocationPermissionRequest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** When Record may still ask for location, and when only Settings can allow it, by how the system's prompt was answered. */
@RunWith(RobolectricTestRunner::class)
// Robolectric's newest SDK, below the app's compile SDK.
@Config(sdk = [36], application = Application::class)
class LocationPermissionTest {
    private var screen = Screen()

    @Test fun aPhoneThatNeverAskedCanAsk() = assertTrue(screen.canAsk())

    @Test
    fun aPromptClosedWithoutAnAnswerCanShowAgain() {
        screen.answer(granted = false, rationale = false)
        assertTrue(screen.canAsk())
    }

    @Test
    fun theSecondRefusalLeavesOnlySettings() {
        screen.answer(granted = false, rationale = true)
        assertTrue(screen.canAsk())
        screen.answer(granted = false, rationale = false)
        assertFalse(screen.canAsk())
    }

    @Test
    fun aRefusalAfterAClosedPromptCanAskOnceMore() {
        screen.answer(granted = false, rationale = false)
        screen.answer(granted = false, rationale = true)
        assertTrue(screen.canAsk())
        screen.answer(granted = false, rationale = false)
        assertFalse(screen.canAsk())
    }

    /** Start must never do nothing, and Android doesn't tell a prompt closed twice from one it no longer shows. */
    @Test
    fun aPromptClosedTwiceLeavesOnlySettings() {
        repeat(2) { screen.answer(granted = false, rationale = false) }
        assertFalse(screen.canAsk())
    }

    @Test
    fun theAnswersOutliveTheScreen() {
        screen.answer(granted = false, rationale = true)
        screen = Screen()
        screen.answer(granted = false, rationale = false)
        assertFalse(screen.canAsk())
        screen = Screen()
        assertFalse(screen.canAsk())
    }

    /** Allowed in Settings, then taken away there: Android asks afresh, so the old refusals no longer count. */
    @Test
    fun aGrantForgetsTheRefusalsBeforeIt() {
        repeat(2) { screen.answer(granted = false, rationale = false) }
        screen.answer(granted = true, rationale = false)
        assertTrue(screen.canAsk())
        screen.answer(granted = false, rationale = false)
        assertTrue(screen.canAsk())
    }

    /** Record's two permission helpers in an activity, with the system's prompt played by [answer]. */
    private class Screen {
        private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        private val results = mutableListOf<Boolean>()
        private var granted = false
        private lateinit var request: () -> Unit
        lateinit var canAsk: () -> Boolean
            private set

        private val prompt =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry =
                    object : ActivityResultRegistry() {
                        override fun <I, O> onLaunch(
                            requestCode: Int,
                            contract: ActivityResultContract<I, O>,
                            input: I,
                            options: ActivityOptionsCompat?,
                        ) {
                            dispatchResult(requestCode, mapOf(Manifest.permission.ACCESS_FINE_LOCATION to granted))
                        }
                    }
            }

        init {
            activity.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides prompt) {
                    request = rememberLocationPermissionRequest { results += it }
                    canAsk = rememberCanAskForLocation()
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
        }

        /** Taps Start; [rationale] is whether Android then offers one, as it does only between the first refusal and the last. */
        fun answer(granted: Boolean, rationale: Boolean) {
            this.granted = granted
            shadowOf(activity.packageManager).setShouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION, rationale)
            val before = results.size
            request()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(listOf(granted), results.drop(before))
        }
    }
}
