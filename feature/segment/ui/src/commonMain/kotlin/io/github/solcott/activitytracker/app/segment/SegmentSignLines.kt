package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.colors
import io.github.solcott.activitytracker.app.ui.string

/**
 * The sign's lines under the name (segments/segment-page): its original name when renamed, and "on" and each trail it lies on, each opening
 * its Trail page, in the sign's ink.
 */
@Composable
internal fun SignLines(state: SegmentState) {
    val colors = state.sign(LocalUnitSystem.current)?.look?.colors() ?: return
    Column {
        state.originalName?.let {
            Text(PlaceNameTexts.originally(it).string(), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        if (state.trails.isNotEmpty()) {
            FlexBox(
                Modifier.padding(top = 4.dp),
                config = {
                    wrap(FlexWrap.Wrap)
                    alignItems(FlexAlignItems.Center)
                    columnGap(6.dp)
                },
            ) {
                Text(SegmentPageTexts.onTrails.string(), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                state.trails.forEach { trail ->
                    Text(
                        trail.name,
                        Modifier.clickable(role = Role.Button) { state.eventSink(SegmentEvent.OpenTrail(trail.uri)) }
                            .padding(vertical = 6.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.Underline),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
