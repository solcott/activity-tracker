package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton

/** A notice with More and an action, a notice of a line alone, and the destructive button beside an outlined one (DESIGN.md). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun NoticesAndDestructiveButton() {
    ComponentPreview {
        AppNotice(
            title = "New permissions needed",
            line = "Sign in again to give Activity Tracker the permissions it now needs.",
            more = "Sign in again to share activities with Followers, Mutuals or Only me.",
        ) {
            AppSecondaryButton(onClick = {}) { Text("Sign in again") }
        }
        AppNotice(title = "Your session expired", line = "Sign in again to carry on. Your recording is still running.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSecondaryButton(onClick = {}) { Text("Done") }
            AppDestructiveButton(onClick = {}) { Text("Block bob") }
            AppDestructiveButton(onClick = {}, enabled = false) { Text("Block") }
        }
    }
}
