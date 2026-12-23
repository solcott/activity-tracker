package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.gps_status_good
import io.github.solcott.activitytracker.composeApp.resources.gps_status_lost
import io.github.solcott.activitytracker.composeApp.resources.gps_status_searching
import io.github.solcott.activitytracker.composeApp.resources.gps_status_weak
import org.jetbrains.compose.resources.stringResource

/**
 * The GPS status (DESIGN.md "GPS status"): the platform's own location icon with Material's signal bars after it. Its accessible name says
 * the state ("GPS is good"), so a screen reader reads it wherever it sits. Ink for Good, ink muted for Weak, an empty target in ink muted
 * for Searching and a crossed-out one in the error colour for Lost; never violet or amber.
 */
@Composable
fun AppGpsStatus(state: GpsGlyph, modifier: Modifier = Modifier, size: Dp = STATUS_ICON_SIZE) {
    val name = stringResource(gpsStatusName(state))
    val colour =
        when (state) {
            GpsGlyph.Searching,
            GpsGlyph.Weak -> MaterialTheme.colorScheme.onSurfaceVariant
            GpsGlyph.Good -> MaterialTheme.colorScheme.onSurface
            GpsGlyph.Lost -> MaterialTheme.colorScheme.error
        }
    val icon =
        when (state) {
            GpsGlyph.Searching -> AppIcon.GpsSearching
            GpsGlyph.Weak,
            GpsGlyph.Good -> AppIcon.GpsFixed
            GpsGlyph.Lost -> AppIcon.GpsLost
        }
    val lit =
        when (state) {
            GpsGlyph.Searching,
            GpsGlyph.Lost -> null
            GpsGlyph.Weak -> MaterialIcons.SignalBarsWeak
            GpsGlyph.Good -> AppIcon.SignalBars.material
        }
    Row(modifier.semantics { contentDescription = name }) {
        Icon(icon.material, contentDescription = null, Modifier.size(size), tint = colour)
        Box {
            // Every bar, faint, under the lit ones.
            Icon(
                AppIcon.SignalBars.material,
                contentDescription = null,
                Modifier.size(size),
                tint = MaterialTheme.colorScheme.outlineVariant,
            )
            if (lit != null) Icon(lit, contentDescription = null, Modifier.size(size), tint = colour)
        }
    }
}

/**
 * The pill that floats over a live map's top edge holding statuses (DESIGN.md "Live capture"): the [AppGpsStatus] first, then any sensor
 * beside it. A surface in the sheet's colour with a small shadow so it reads on any map.
 */
@Composable
fun AppStatusPill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    AppMapSurface(modifier) {
        Row(
            Modifier.heightIn(min = PILL_HEIGHT).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * The status pill as one button (record/sensors): tapping anywhere on it calls [onClick], and a screen reader reads it as [label] alone
 * (Material keeps its touch target at least 48dp tall), "GPS good, heart rate 142. Sensors", in place of each glyph's name.
 */
@Composable
fun AppStatusPill(onClick: () -> Unit, label: String, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    AppMapSurface(
        modifier.clearAndSetSemantics {
            contentDescription = label
            role = Role.Button
        },
        onClick = onClick,
    ) {
        Row(
            Modifier.heightIn(min = PILL_HEIGHT).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** The name a screen reader reads for [state], which the sheet also says once when the signal turns Weak or Lost. */
fun gpsStatusName(state: GpsGlyph) =
    when (state) {
        GpsGlyph.Searching -> Res.string.gps_status_searching
        GpsGlyph.Weak -> Res.string.gps_status_weak
        GpsGlyph.Good -> Res.string.gps_status_good
        GpsGlyph.Lost -> Res.string.gps_status_lost
    }

/** How large [AppGpsStatus] and [AppHeartStatus] draw their icons in the status pill. */
internal val STATUS_ICON_SIZE = 20.dp
private val PILL_HEIGHT = 36.dp
