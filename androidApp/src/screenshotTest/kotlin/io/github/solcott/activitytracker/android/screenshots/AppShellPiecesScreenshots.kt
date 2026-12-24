package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.InboxMark
import io.github.solcott.activitytracker.app.ui.YouAvatar
import io.github.solcott.activitytracker.app.ui.YourWeekCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddFab
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddScrim
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddSplitButton
import io.github.solcott.activitytracker.app.ui.adaptive.rememberShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.shellColors
import io.github.solcott.activitytracker.app.week.YourWeekSamples
import kotlinx.collections.immutable.persistentListOf

/** The app shells' shared pieces (ui/app-shell): Add's FAB menu and split button, the Your week card, and You as the avatar. */
private val addItems =
    persistentListOf(
        AppMenuItem("Record", AppIcon.Record) {},
        AppMenuItem("Manual activity", AppIcon.ManualEntry) {},
        AppMenuItem("Import a file", AppIcon.Import) {},
    )

@PreviewTest
@PreviewComponentVariants
@Composable
private fun ShellAddClosed() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ShellAddFab("Add activity", addItems)
            ShellAddSplitButton("Add activity", onMain = {}, items = addItems)
        }
    }
}

/** The FAB menu open over its scrim, its choices risen above the toggle. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ShellAddOpen() {
    ScreenPreview {
        val add = rememberShellAdd().apply { expanded = true }
        Box(Modifier.fillMaxSize()) {
            ShellAddScrim(add)
            ShellAddFab("Add activity", addItems, Modifier.align(Alignment.BottomEnd).padding(16.dp), add)
        }
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun YourWeek() {
    ComponentPreview {
        YourWeekCard(YourWeekSamples.full)
        YourWeekCard(YourWeekSamples.folded)
    }
}

/** From 560dp wide the figures sit beside the bars. */
@PreviewTest
@Preview(name = "wide", widthDp = 752, heightDp = 240, device = SCREENSHOT_DEVICE)
@Preview(name = "wide-dark", widthDp = 752, heightDp = 240, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun YourWeekWide() {
    ComponentPreview { YourWeekCard(YourWeekSamples.oneRun) }
}

/** You with a photo (the preview's placeholder) and without, chosen and not. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun YouAvatars() {
    ComponentPreview {
        val ring = shellColors().selected
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            YouAvatar("https://example.com/avatar.jpg", selected = true, ring = ring)
            YouAvatar("https://example.com/avatar.jpg", selected = false, ring = ring)
            YouAvatar(null, selected = true, ring = ring)
            YouAvatar(null, selected = false, ring = ring)
        }
    }
}

/** You on the bar's dusk while the Inbox holds something: with a photo and without, chosen and not. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun YouMarked() {
    ComponentPreview {
        val colors = shellColors()
        val mark = InboxMark(colors.onDusk, colors.dusk)
        Row(
            Modifier.background(colors.dusk).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onDusk) {
                YouAvatar("https://example.com/avatar.jpg", selected = true, ring = colors.onDusk, mark = mark)
                YouAvatar("https://example.com/avatar.jpg", selected = false, ring = colors.onDusk, mark = mark)
                YouAvatar(null, selected = true, ring = colors.onDusk, mark = mark)
                YouAvatar(null, selected = false, ring = colors.onDusk, mark = mark)
            }
        }
    }
}
