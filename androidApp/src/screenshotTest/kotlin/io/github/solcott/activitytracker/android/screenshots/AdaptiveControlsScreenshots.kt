package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppAddRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppButtonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppListSection
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitch
import io.github.solcott.activitytracker.app.ui.adaptive.AppTabs
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.StatusBadge
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf

@PreviewTest
@PreviewComponentVariants
@Composable
private fun Buttons() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppButton(onClick = {}) { Text("Save") }
            AppSecondaryButton(onClick = {}) { Text("Edit") }
            AppTextButton(onClick = {}) { Text("Retry") }
            AppIconButton(AppIcon.Settings, contentDescription = "Settings", onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(onClick = {}, enabled = false) { Text("Save") }
            AppSecondaryButton(onClick = {}, enabled = false) { Text("Edit") }
            AppIconButton(AppIcon.Add, contentDescription = "Add", onClick = {}, filled = true)
        }
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun TextFields() {
    ComponentPreview {
        AppTextField(textFieldStateOf("Morning Ride"), label = "Title")
        AppTextField(textFieldStateOf(), label = "Weight", placeholder = "70", supportingText = "Kilograms")
        AppTextField(textFieldStateOf("0"), label = "Distance", isError = true, supportingText = "Enter a distance")
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun Toggles() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppCheckbox(checked = true, onCheckedChange = {})
            AppCheckbox(checked = false, onCheckedChange = {})
            AppSwitch(checked = true, onCheckedChange = {})
            AppSwitch(checked = false, onCheckedChange = {})
        }
        AppTabs(persistentListOf("Feed", "Events", "Discussions", "Stats", "About"), selected = 1, onSelect = {})
        AppChoiceRow(persistentListOf("Metric", "Imperial"), selected = 1, onSelect = {})
        AppChoiceRow(persistentListOf("Going", "Maybe", "Not going"), selected = -1, onSelect = {}, even = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilterChip(selected = true, onClick = {}, label = { Text("Rides") })
            AppFilterChip(selected = false, onClick = {}, label = { Text("Runs") })
        }
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun CardAndTopBar() {
    ComponentPreview {
        AppTopBar("Ridge Trail", onBack = {}, subtitle = "Segment") {
            AppIconButton(AppIcon.Search, contentDescription = "Search", onClick = {})
        }
        AppGroup(top = 0.dp, inset = 0.dp) {
            Column {
                Text("Moving time")
                Text("1:00:00")
            }
        }
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun ListSectionAndRows() {
    ComponentPreview {
        AppListSection("Privacy & sharing") {
            AppListRow("Activity defaults", summary = "Followers", onClick = {}, selected = true)
            AppListRow("Privacy zones", summary = "2 zones", onClick = {})
            AppListRow("Segment matching", trailing = { AppSwitch(true, onCheckedChange = null) })
            AppListRow("Blocked accounts", onClick = {}, enabled = false)
            AppAddRow("Add a sport", onClick = {}, help = "Give a sport zones of its own")
        }
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun StatusBadges() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusBadge("Pending", AppIcon.Schedule)
            StatusBadge("Full", AppIcon.People)
            StatusBadge("Open", AppIcon.Check)
            StatusBadge("Closed", AppIcon.Closed, alert = true)
        }
    }
}

/**
 * A region's buttons in `AppButtonRow` (a trail's Report conditions and Add photos): side by side in halves while both labels fit, and
 * stacked at the full width once one would wrap.
 */
@PreviewTest
@Preview(name = "wide", widthDp = 600, heightDp = 120, device = SCREENSHOT_DEVICE)
@Preview(name = "phone", widthDp = 360, heightDp = 160, device = SCREENSHOT_DEVICE)
@Preview(name = "phone-large-text", widthDp = 400, heightDp = 180, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Composable
private fun ButtonRows() {
    ComponentPreview {
        AppButtonRow {
            AppButton(onClick = {}) { Text("Report conditions", maxLines = 1) }
            AppSecondaryButton(onClick = {}) { Text("Add photos", maxLines = 1) }
        }
    }
}
