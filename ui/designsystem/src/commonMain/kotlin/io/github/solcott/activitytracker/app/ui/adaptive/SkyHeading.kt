package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.ui.theme.WebChromeColors
import kotlinx.collections.immutable.ImmutableList

/** What [SkyTopBar] draws: the title, subtitle and actions on the sky, then the ranges, unless the page's [header] goes on from it. */
@Composable
@Suppress("LongParameterList") // The heading's parts, each passed in.
internal fun SkyContent(
    colors: WebChromeColors,
    title: String?,
    subtitle: String?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    skyWeek: SkyWeek?,
    header: PageHeader,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < WindowWidth.MEDIUM_MIN
        CompositionLocalProvider(LocalContentColor provides colors.onSky) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().background(colors.sky), contentAlignment = Alignment.TopCenter) {
                    Row(
                        Modifier.widthIn(max = WebChromeMaxWidth)
                            .fillMaxWidth()
                            .padding(horizontal = webChromeMargin(compact))
                            .padding(top = if (compact) 12.dp else 28.dp, bottom = if (compact) 4.dp else 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        // A title of several lines keeps its icon and the actions beside its first.
                        verticalAlignment = if (header == PageHeader.None) Alignment.CenterVertically else Alignment.Top,
                    ) {
                        if (titleIcon != null && (title != null || header == PageHeader.None)) {
                            Box(Modifier.height(ACTION_LINE), contentAlignment = Alignment.Center) { titleIcon() }
                        }
                        val firstLine = if (compact && header != PageHeader.None) Modifier.padding(top = COMPACT_TITLE_TOP) else Modifier
                        SkyWords(title, subtitle, titleMenu, colors, compact, whole = header != PageHeader.None, firstLine.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                    }
                }
                // The sky goes on into the page's header, which the ranges would cut off from it.
                if (header != PageHeader.None) return@Column
                val ranges = Modifier.fillMaxWidth().height(if (compact) 72.dp else 120.dp)
                // Whether the week has grown in this visit: the page's, above the choice below, so a week that goes and comes back
                // doesn't rise again.
                var grown by rememberSaveable { mutableStateOf(false) }
                // The athlete's weeks on the feed and their own profile; the default ranges everywhere else.
                if (skyWeek != null) WeekRanges(skyWeek, colors, compact, grown, { grown = true }, ranges) else RidgeRanges(colors, ranges)
            }
        }
    }
}

/** A heading of [actions] alone: a thin strip of the sky with no ranges, so the page's map keeps the room. */
@Composable
internal fun SkyActions(colors: WebChromeColors, actions: @Composable RowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().background(colors.sky), contentAlignment = Alignment.TopCenter) {
        CompositionLocalProvider(LocalContentColor provides colors.onSky) {
            Row(
                Modifier.widthIn(max = WebChromeMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = webChromeMargin(maxWidth < WindowWidth.MEDIUM_MIN))
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

/** The heading's words: the title, then [subtitle] under it. */
@Composable
private fun SkyWords(
    title: String?,
    subtitle: String?,
    titleMenu: ImmutableList<AppMenuItem>?,
    colors: WebChromeColors,
    compact: Boolean,
    whole: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.then(if (title != null) Modifier.semantics { heading() } else Modifier)) {
        if (title != null) SkyTitle(title, titleMenu, colors, compact, whole)
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSkyMuted,
                modifier = Modifier.padding(top = 6.dp),
                // A line saying what a page is (the front page's) wraps once on a phone.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The heading's title, a picker with [titleMenu]; [whole] shows every line of it. */
@Composable
private fun SkyTitle(title: String, titleMenu: ImmutableList<AppMenuItem>?, colors: WebChromeColors, compact: Boolean, whole: Boolean) {
    val style =
        if (compact) {
            MaterialTheme.typography.headlineMedium.copy(color = colors.onSky)
        } else {
            // A website's page heading: larger than the app's display size, tightened (ui/web-shell).
            MaterialTheme.typography.displaySmall.copy(
                color = colors.onSky,
                fontSize = SKY_HEADING,
                lineHeight = SKY_HEADING_LINE,
                letterSpacing = SKY_HEADING_TRACKING,
            )
        }
    if (titleMenu != null) {
        TopBarTitle(title, style, titleMenu, maxLines = 2)
    } else {
        // A heading wraps once before it gives up, as a website's would; the bar's copy stays one line. One that opens a page's header is
        // the only place its title is read whole, so it takes the lines it needs. What names the page can be copied (ui/text-selection).
        SelectableText { TopBarTitle(title, style, null, maxLines = if (whole) Int.MAX_VALUE else 2) }
    }
}

/** An action's height, which a heading's icon and first line are centred on. */
private val ACTION_LINE = 48.dp
private val COMPACT_TITLE_TOP = 6.dp
private val SKY_HEADING = 40.sp
private val SKY_HEADING_LINE = 48.sp
private val SKY_HEADING_TRACKING = (-0.6).sp
