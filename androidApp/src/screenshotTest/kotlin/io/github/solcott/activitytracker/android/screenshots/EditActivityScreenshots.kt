package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.edit.EditActivityState
import io.github.solcott.activitytracker.app.edit.EditActivityUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun EditActivityLoaded() {
    ScreenPreview { EditActivityUi(EditActivitySamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun EditActivityStates(@PreviewParameter(EditActivityStates::class) state: EditActivityState) {
    ScreenPreview { EditActivityUi(state) }
}

class EditActivityStates :
    OtherSamples<EditActivityState>(
        EditActivitySamples.all +
            (EditActivitySamples.variants -
                EditActivitySamples.mentions.keys -
                "full" -
                "keptPublic" -
                "strengthSheet" -
                "swimSheet" -
                "venuePickerNearby" -
                "venuePickerDenied"),
    )

/** Brought in from another app (feed/formy-adoption): the ink line under Who sees it, a tall phone to reach the card. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_800, device = SCREENSHOT_DEVICE)
@Composable
private fun EditActivityKeptPublic() {
    ScreenPreview { EditActivityUi(EditActivitySamples.variants.getValue("keptPublic")) }
}

/** The venue picker sample in dark (sites/venues), as EditActivityStates renders it in light. */
@PreviewTest
@Preview(name = "phoneDark", widthDp = 400, heightDp = 500, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun EditActivityVenuePickerDark() {
    ScreenPreview { EditActivityUi(EditActivitySamples.variants.getValue("venuePicker")) }
}
