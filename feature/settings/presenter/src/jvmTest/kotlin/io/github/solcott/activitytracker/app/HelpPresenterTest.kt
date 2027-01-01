package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.HelpEvent
import io.github.solcott.activitytracker.app.settings.HelpPresenter
import io.github.solcott.activitytracker.app.settings.HelpScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** The Help page goes back to Settings (ui/help). */
class HelpPresenterTest {
    @Test
    fun backLeavesThePage() = runTest {
        val navigator = FakeNavigator(SettingsScreen, HelpScreen)
        presenterTestOf({ HelpPresenter(navigator) }) {
            awaitItem().eventSink(HelpEvent.Back)
            assertEquals(HelpScreen, navigator.awaitPop().poppedScreen)
        }
    }
}
