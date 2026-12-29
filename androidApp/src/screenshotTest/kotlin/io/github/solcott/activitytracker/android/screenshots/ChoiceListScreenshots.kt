package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanation
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import kotlinx.collections.immutable.persistentListOf

/** An open strip's choices, one unavailable, under a closed strip, then an explanation folded to its line (DESIGN.md). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ChoicesAndExplanations() {
    ComponentPreview {
        AppGroup(top = 0.dp, inset = 0.dp) {
            AppSummaryStrip("Heart rate", "Followers", isOpen = true, onToggle = {}) {
                AppChoiceList(
                    persistentListOf(
                        AppChoice("public", "Public", "Anyone, signed in or not", unavailable = "Wider than who sees new activities"),
                        AppChoice("followers", "Followers", "People who follow you"),
                        AppChoice("mutuals", "Mutuals", "People you follow who follow you back"),
                        AppChoice("self", "Only me", "No one else"),
                    ),
                    selected = "followers",
                    onSelect = {},
                )
            }
            AppStripDivider()
            AppSummaryStrip("Power", "Only me", isOpen = false, onToggle = {})
        }
        AppExplanation(
            "Shares a copy of your routes with the app's server to find your segments.",
            more = "No one else sees it. Turning this off deletes those copies.",
        )
    }
}
