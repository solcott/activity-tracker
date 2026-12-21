package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChromeActions
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test

/** ui/share-link: the activity page's top bar offers Copy link on desktop and web, to the owner and to anyone else who sees it. */
@OptIn(ExperimentalTestApi::class)
class ActivityShareUiTest {
    private fun showsCopyLink(page: ActivityDetailPage) = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithContentDescription("Copy link").assertExists()
    }

    @Test fun someoneElsesActivity() = showsCopyLink(ActivityDetailSamples.page)

    @Test fun theOwnersOwn() = showsCopyLink(ActivityDetailSamples.page.copy(isOwn = true))

    @Test
    fun noLinkNoShare() = runComposeUiTest {
        val page = ActivityDetailSamples.page.copy(shareLink = null)
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithContentDescription("Copy link").assertDoesNotExist()
    }

    /** The toolbar follows the page as it loads: Copy link once the activity has. */
    @Test
    fun inDesktopsToolbarOnceLoaded() = runComposeUiTest {
        val chrome = DesktopChrome()
        var content by mutableStateOf(ContentStates.loading<ActivityDetailPage?>(null))
        setContent {
            AppPreview(platform = UiPlatform.Desktop, width = WindowWidth.Expanded) {
                CompositionLocalProvider(LocalDesktopChrome provides chrome) {
                    Column {
                        Row { DesktopChromeActions(chrome) }
                        ActivityDetailUi(ActivityDetailState(content, eventSink = {}))
                    }
                }
            }
        }
        onNodeWithContentDescription("Copy link").assertDoesNotExist()
        content = ContentStates.loaded(ActivityDetailSamples.page)
        waitForIdle()
        onNodeWithContentDescription("Copy link").assertExists()
    }

    /** In desktop's shell the page's bar goes to the toolbar (ui/app-shell), and Copy link with it, at every width. */
    @Test
    fun inDesktopsToolbar() {
        for (width in WindowWidth.entries) {
            runComposeUiTest {
                val chrome = DesktopChrome()
                setContent {
                    AppPreview(platform = UiPlatform.Desktop, width = width) {
                        CompositionLocalProvider(LocalDesktopChrome provides chrome) {
                            Column {
                                Row { DesktopChromeActions(chrome) }
                                ActivityDetailUi(ActivityDetailState(ContentStates.loaded(ActivityDetailSamples.page), eventSink = {}))
                            }
                        }
                    }
                }
                onNodeWithContentDescription("Copy link").assertExists("at $width")
            }
        }
    }
}
