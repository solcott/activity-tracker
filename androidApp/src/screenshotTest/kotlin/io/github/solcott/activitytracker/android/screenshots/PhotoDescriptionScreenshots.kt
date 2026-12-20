package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.ui.PhotoAltChip
import io.github.solcott.activitytracker.app.ui.PhotoReminderNote
import kotlinx.collections.immutable.persistentListOf

/**
 * feed/photo-descriptions: the ALT chip on a light and a dark photo, undescribed and described, then the reminder of photos with no
 * description, with Describe and Don't remind me.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun PhotoDescriptionParts() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Color(0xFFDCE6D2) to false, Color(0xFF2E3B2A) to true).forEachIndexed { index, (photo, described) ->
                Box(Modifier.size(88.dp).clip(RoundedCornerShape(8.dp)).background(photo)) {
                    PhotoAltChip(described, index, onClick = {}, modifier = Modifier.align(Alignment.BottomStart))
                }
            }
        }
        PhotoReminderNote(PhotoDescriptions(described = persistentListOf(true, false, false), remindOn = true))
    }
}
