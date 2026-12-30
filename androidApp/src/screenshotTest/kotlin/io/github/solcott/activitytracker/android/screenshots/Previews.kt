package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.preview.SessionPreviewSubUis
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem

/**
 * The device every screenshot renders on: 2x (320dpi), not layoutlib's default 2.625x. Comparing and writing the images costs per pixel and
 * is most of the suite's time (the engine diffs every pixel and writes a PNG for each), so this renders 1.7x fewer pixels for the same
 * layouts. A preview's `widthDp` and `heightDp` still set its size.
 */
const val SCREENSHOT_DEVICE = "spec:width=411dp,height=891dp,dpi=320"

/** A place page with its amenities (places/amenities) at a tall phone's size and an expanded window's, each light and dark. */
@Preview(name = "tall-phone", widthDp = 400, heightDp = 1600, device = SCREENSHOT_DEVICE)
@Preview(name = "tall-phone-dark", widthDp = 400, heightDp = 1600, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "expanded", widthDp = 900, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Preview(name = "expanded-dark", widthDp = 900, heightDp = 1000, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
annotation class PreviewAmenityPageSizes

/** A screen's primary sample at compact, medium and expanded widths (400, 610, 900dp), each 400, 500 and 1000dp tall. */
@Preview(name = "400x400", widthDp = 400, heightDp = 400, device = SCREENSHOT_DEVICE)
@Preview(name = "400x500", widthDp = 400, heightDp = 500, device = SCREENSHOT_DEVICE)
@Preview(name = "400x1000", widthDp = 400, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Preview(name = "610x400", widthDp = 610, heightDp = 400, device = SCREENSHOT_DEVICE)
@Preview(name = "610x500", widthDp = 610, heightDp = 500, device = SCREENSHOT_DEVICE)
@Preview(name = "610x1000", widthDp = 610, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Preview(name = "900x400", widthDp = 900, heightDp = 400, device = SCREENSHOT_DEVICE)
@Preview(name = "900x500", widthDp = 900, heightDp = 500, device = SCREENSHOT_DEVICE)
@Preview(name = "900x1000", widthDp = 900, heightDp = 1000, device = SCREENSHOT_DEVICE)
annotation class PreviewScreenSizes

/** A phone-sized window, where a screen's other samples render. */
@Preview(name = "phone", widthDp = 400, heightDp = 500, device = SCREENSHOT_DEVICE) annotation class PreviewPhoneSize

/** A phone window tall enough for a long page's whole layout, such as the Segment page down to its efforts. */
@Preview(name = "tall-phone", widthDp = 400, heightDp = 1600, device = SCREENSHOT_DEVICE) annotation class PreviewTallPhoneSize

/** A screen's primary sample at phone size in dark theme and at 1.5x font scale. */
@Preview(name = "dark", widthDp = 400, heightDp = 500, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 500, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
annotation class PreviewScreenVariants

/**
 * A group of shared components in light and dark theme, each at 1x and 1.5x font scale, 400x480dp (layoutlib renders a preview without a
 * height at the device's).
 */
@Preview(name = "light", widthDp = 400, heightDp = 480, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 480, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 480, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 480, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
annotation class PreviewComponentVariants

/**
 * A card taller than a component's frame (feed/feed-cards): light and dark, each at 1x and 1.5x font scale, on a phone, and light and dark
 * at the readable list's width (720dp, an Expanded window's column), where a card's mosaic is taller.
 */
@Preview(name = "light", widthDp = 400, heightDp = 800, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 960, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 800, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 960, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 752, heightDp = 800, device = SCREENSHOT_DEVICE)
@Preview(name = "wide-dark", widthDp = 752, heightDp = 800, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
annotation class PreviewCardVariants

/**
 * [AppPreview] sized by the preview, in the preview's theme, with auto focus off: layoutlib can't show the keyboard a focused field opens
 * and now and then crashes trying to.
 */
@Composable
fun ScreenPreview(isNavRoot: Boolean = false, units: UnitSystem = UnitSystem.Metric, content: @Composable () -> Unit) {
    AppPreview(
        subUis = SessionPreviewSubUis,
        width = null,
        darkTheme = isSystemInDarkTheme(),
        units = units,
        isNavRoot = isNavRoot,
        autoFocus = false,
        content = content,
    )
}

/** Shared components stacked on the theme's background. */
@Composable
fun ComponentPreview(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ScreenPreview {
        Column(
            modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** A screen's loaded sample, the one its [PreviewScreenSizes] and [PreviewScreenVariants] previews render. */
fun <T> Map<String, T>.loaded(): T = getValue(SampleKind.LOADED)

/**
 * A screen's samples other than loaded, so a new sample gets a screenshot without a code change. The IDE names each by its sample kind; the
 * screenshot engine numbers them in the samples' order.
 */
open class OtherSamples<T>(all: Map<String, T>) : PreviewParameterProvider<T> {
    private val samples = all.filterKeys { it != SampleKind.LOADED }.toList()

    override val values: Sequence<T> = samples.asSequence().map { it.second }

    override fun getDisplayName(index: Int): String = samples[index].first
}

/**
 * An entry form's card or strip (`EntryFieldsScreenshots`, `RecordingWhenScreenshots`): light, dark, the largest text, and four fields
 * across in a wide window.
 */
@Preview(name = "light", widthDp = 400, heightDp = 860, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 860, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 2_050, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 720, heightDp = 600, device = SCREENSHOT_DEVICE)
internal annotation class PreviewEntry
