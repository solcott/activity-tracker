package io.github.solcott.activitytracker.app.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.runtime.Navigator

/**
 * Keeps something outside the app in step with the back stack, placed by `App` while a session is open and while signed out: the web app's
 * address bar and history (ui/web-history). The other shells have none.
 */
@Stable
interface BackStackSync {
    @Composable fun Sync(backStack: SaveableBackStack, navigator: Navigator, viewerDid: String)

    /** The same for the signed-out stack: a shared page with the front page over it (feed/signed-out-pages). */
    @Composable fun SyncSignedOut(backStack: SaveableBackStack, navigator: Navigator)

    /** No sync: Android and desktop. */
    companion object None : BackStackSync {
        @Composable override fun Sync(backStack: SaveableBackStack, navigator: Navigator, viewerDid: String) = Unit

        @Composable override fun SyncSignedOut(backStack: SaveableBackStack, navigator: Navigator) = Unit
    }
}
