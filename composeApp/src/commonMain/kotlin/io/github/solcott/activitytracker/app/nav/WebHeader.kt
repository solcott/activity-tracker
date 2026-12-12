package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeTitle
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeColors
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin
import io.github.solcott.activitytracker.app.ui.handleLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.export_data
import io.github.solcott.activitytracker.composeApp.resources.feed_add
import io.github.solcott.activitytracker.composeApp.resources.feed_add_manual
import io.github.solcott.activitytracker.composeApp.resources.feed_import
import io.github.solcott.activitytracker.composeApp.resources.nav_menu
import io.github.solcott.activitytracker.composeApp.resources.profile_title
import io.github.solcott.activitytracker.composeApp.resources.settings_title
import io.github.solcott.activitytracker.composeApp.resources.web_footer_about
import io.github.solcott.activitytracker.composeApp.resources.web_footer_explore
import io.github.solcott.activitytracker.composeApp.resources.web_footer_privacy
import io.github.solcott.activitytracker.composeApp.resources.web_footer_signed_in_as
import io.github.solcott.activitytracker.composeApp.resources.web_footer_source
import io.github.solcott.activitytracker.composeApp.resources.web_footer_tagline
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The web shell's bar (ui/web-shell), pinned over every page: the wordmark, Feed, Search and Clubs, the shown page's title once its heading
 * has scrolled under it ([WebChromeTitle]), then Add activity and You. In a [compact] window: the wordmark, Add and a menu of the
 * destinations. It casts a shadow once the page's sky has gone, since the page then passes under it.
 */
@Composable
internal fun WebHeader(
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    navigator: Navigator,
    chrome: WebChrome,
    shellAdd: ShellAdd,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = webChromeColors()
    val shadow = 6.dp
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                val gone = chrome.page?.barState?.collapsedFraction ?: 0f
                shadowElevation = if (gone >= 1f) shadow.toPx() else 0f
            }
            .background(colors.sky)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onSky) {
            Row(
                Modifier.widthIn(max = WebChromeMaxWidth).fillMaxWidth().height(BAR_HEIGHT).padding(horizontal = webChromeMargin(compact)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Wordmark(onClick = { select(TopLevelDestination.Feed) })
                if (compact) {
                    Spacer(Modifier.weight(1f))
                    AddActivity(navigator, shellAdd, compact = true)
                    DestinationMenu(current, select)
                } else {
                    Spacer(Modifier.size(28.dp))
                    Row(Modifier.fillMaxHeight()) {
                        listOf(TopLevelDestination.Feed, TopLevelDestination.Search, TopLevelDestination.Clubs).forEach { destination ->
                            HeaderLink(destination.title.string(), destination == current) { select(destination) }
                        }
                    }
                    Spacer(Modifier.size(12.dp))
                    // Takes all the room between the links and the actions, so a long title ellipsizes only when it must.
                    Box(Modifier.weight(1f)) { WebChromeTitle(chrome) }
                    Spacer(Modifier.size(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AddActivity(navigator, shellAdd, compact = false)
                        YouButton(current == TopLevelDestination.You) { select(TopLevelDestination.You) }
                    }
                }
            }
        }
    }
}

/** The peak mark and the app's name, which open the feed. */
@Composable
private fun Wordmark(onClick: () -> Unit) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.skyFocusRing(focused, colors.onSky, shape)
            .clip(shape)
            .clickable(interactions, LocalIndication.current, role = Role.Button, onClick = onClick)
            .handCursor()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(width = 26.dp, height = 18.dp)) {
            val w = size.width
            val h = size.height
            drawPath(
                Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.28f, h * 0.33f)
                    lineTo(w * 0.44f, h * 0.6f)
                    lineTo(w * 0.66f, 0f)
                    lineTo(w, h)
                    close()
                },
                colors.onSky,
            )
        }
        Text(
            stringResource(Res.string.app_name),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.onSky,
            maxLines = 1,
        )
    }
}

/** A destination's link: muted until hovered, focused or current; the current one underlined in white. */
@Composable
private fun HeaderLink(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    Box(
        Modifier.fillMaxHeight()
            .drawBehind {
                // The current page's underline, under the text and as wide as it.
                if (selected) {
                    val inset = 14.dp.toPx()
                    val thick = 3.dp.toPx()
                    drawRoundRect(
                        colors.onSky,
                        topLeft = Offset(inset, size.height - 12.dp.toPx() - thick),
                        size = Size(size.width - inset * 2, thick),
                        cornerRadius = CornerRadius(thick / 2),
                    )
                }
            }
            .semantics { this.selected = selected }
            .hoverable(interactions)
            .clickable(interactions, indication = null, role = Role.Tab, onClick = onClick)
            .handCursor()
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected || hovered || focused) colors.onSky else colors.onSkyMuted,
            modifier =
                if (focused) Modifier.border(2.dp, colors.onSky, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                else Modifier,
        )
    }
}

/**
 * Add activity, the shell's Add on the web (ui/app-shell): a white pill (a round button in a [compact] bar) opening a manual activity or a
 * file import. Its menu is [add]'s, so a page can open it too.
 */
@Composable
private fun AddActivity(navigator: Navigator, add: ShellAdd, compact: Boolean) {
    val colors = webChromeColors()
    val label = stringResource(Res.string.feed_add)
    val manual = stringResource(Res.string.feed_add_manual)
    val import = stringResource(Res.string.feed_import)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Box {
        Row(
            Modifier.skyFocusRing(focused, colors.onSky, CircleShape)
                .clip(CircleShape)
                .background(colors.onSky)
                // A white ripple would vanish on the white pill: it presses in the sky's violet.
                .clickable(interactions, ripple(color = colors.sky), role = Role.Button, onClick = { add.expanded = true })
                .handCursor()
                // The wide pill's label names it; the compact round one is the icon alone.
                .then(if (compact) Modifier.semantics { contentDescription = label } else Modifier)
                .padding(horizontal = if (compact) 8.dp else 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(AppIcon.Add, null, tint = colors.sky, size = 18.dp)
            if (!compact) {
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.sky)
            }
        }
        AppMenu(
            expanded = add.expanded,
            onDismiss = { add.expanded = false },
            items =
                persistentListOf(
                    AppMenuItem(manual, AppIcon.ManualEntry) { navigator.goTo(ManualActivityScreen) },
                    AppMenuItem(import, AppIcon.Import) { navigator.goTo(ImportActivityScreen()) },
                ),
        )
    }
}

/** You: a ring around the person glyph, solid while the profile is shown. */
@Composable
private fun YouButton(selected: Boolean, onClick: () -> Unit) {
    val colors = webChromeColors()
    val label = TopLevelDestination.You.title.string()
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Box(
        Modifier.size(36.dp)
            .skyFocusRing(focused, colors.onSky, CircleShape)
            .clip(CircleShape)
            .background(colors.onSky.copy(alpha = 0.16f))
            .border(2.dp, if (selected) colors.onSky else colors.onSky.copy(alpha = 0.5f), CircleShape)
            .clickable(interactions, LocalIndication.current, role = Role.Tab, onClick = onClick)
            .handCursor()
            .semantics {
                this.selected = selected
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        PlatformIcon(AppIcon.You, null, filled = selected, tint = colors.onSky, size = 20.dp)
    }
}

/** A compact bar's menu of every destination, the current one checked. */
@Composable
private fun DestinationMenu(current: TopLevelDestination?, select: (TopLevelDestination) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val titles = TopLevelDestination.entries.map { it.title.string() }
    Box {
        AppIconButton(AppIcon.Menu, stringResource(Res.string.nav_menu), { open = true })
        AppMenu(
            expanded = open,
            onDismiss = { open = false },
            items =
                TopLevelDestination.entries
                    .mapIndexed { i, destination ->
                        AppMenuItem(titles[i], destination.icon, checked = destination == current) { select(destination) }
                    }
                    .toImmutableList(),
        )
    }
}

/**
 * What the site's footer says ([WebChromeFooter]): the wordmark and what the app is, then Explore (Feed, Search, Clubs), You (Profile,
 * Settings, Export your data, which Account holds) and About: Privacy (the AppView's page, in a new tab, when [privacyUrl] is set), Source
 * code (the repository, in a new tab, when [sourceUrl] is set: debug builds) and who is signed in ([handle], opening the profile). In a
 * compact window Explore and You sit under the wordmark, and About folds into one muted line under them (ui/web-shell).
 */
@Composable
@Suppress("LongParameterList") // The shell's links and what About says.
internal fun WebFooter(
    select: (TopLevelDestination) -> Unit,
    openSettings: () -> Unit,
    openExport: () -> Unit,
    handle: String?,
    privacyUrl: String?,
    sourceUrl: String?,
) {
    val colors = webChromeColors()
    val uriHandler = LocalUriHandler.current
    val openProfile = { select(TopLevelDestination.You) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < WindowWidth.MEDIUM_MIN
        val about: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onDusk,
                )
                Text(
                    stringResource(Res.string.web_footer_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onDuskMuted,
                    modifier = Modifier.widthIn(max = 320.dp),
                )
            }
        }
        val explore: @Composable (Modifier) -> Unit = { modifier ->
            FooterColumn(stringResource(Res.string.web_footer_explore), modifier) {
                listOf(TopLevelDestination.Feed, TopLevelDestination.Search, TopLevelDestination.Clubs).forEach { destination ->
                    FooterLink(destination.title.string()) { select(destination) }
                }
            }
        }
        val you: @Composable (Modifier) -> Unit = { modifier ->
            FooterColumn(TopLevelDestination.You.title.string(), modifier) {
                FooterLink(stringResource(Res.string.profile_title)) { select(TopLevelDestination.You) }
                FooterLink(stringResource(Res.string.settings_title), onClick = openSettings)
                FooterLink(stringResource(Res.string.export_data), onClick = openExport)
            }
        }
        val privacy = stringResource(Res.string.web_footer_privacy)
        val source = stringResource(Res.string.web_footer_source)
        val shownHandle = handle?.let { handleLabel(it) }
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                about(Modifier)
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    explore(Modifier.weight(1f))
                    you(Modifier.weight(1f))
                }
                // About, folded into one muted line: "Privacy · Source code · @alice.test", each part a link.
                FlowRow(Modifier.testTag(WebFooterTags.ABOUT_LINE), verticalArrangement = Arrangement.Center) {
                    val parts =
                        listOfNotNull(
                            privacyUrl?.let { url -> privacy to { uriHandler.openUri(url) } },
                            sourceUrl?.let { url -> source to { uriHandler.openUri(url) } },
                            shownHandle?.let { it to openProfile },
                        )
                    parts.forEachIndexed { i, (text, open) ->
                        if (i > 0) {
                            Text(
                                " · ",
                                Modifier.align(Alignment.CenterVertically).clearAndSetSemantics {},
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onDuskMuted,
                            )
                        }
                        FooterLink(text, small = true, onClick = open)
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                about(Modifier.weight(2f))
                explore(Modifier.weight(1f))
                you(Modifier.weight(1f))
                FooterColumn(stringResource(Res.string.web_footer_about), Modifier.weight(1f).testTag(WebFooterTags.ABOUT_COLUMN)) {
                    privacyUrl?.let { url -> FooterLink(privacy) { uriHandler.openUri(url) } }
                    sourceUrl?.let { url -> FooterLink(source) { uriHandler.openUri(url) } }
                    // "Signed in as @alice.test" on one line where it fits, the handle a link underlined at rest.
                    shownHandle?.let {
                        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(Res.string.web_footer_signed_in_as) + " ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onDuskMuted,
                            )
                            FooterLink(it, underlined = true, onClick = openProfile)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FooterColumn(title: String, modifier: Modifier = Modifier, links: @Composable () -> Unit) {
    val colors = webChromeColors()
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.onDusk,
            modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
        )
        links()
    }
}

/** The footer's About, as tests find it: a column on a wide window, one line on a compact one. */
internal object WebFooterTags {
    const val ABOUT_COLUMN = "web-footer-about"
    const val ABOUT_LINE = "web-footer-about-line"
}

/**
 * A footer link: muted, white and underlined while hovered or focused; an [underlined] one (a handle within a line of text) is underlined
 * at rest too. A [small] one (compact About's line) keeps a full touch target around its smaller text.
 */
@Composable
private fun FooterLink(text: String, small: Boolean = false, underlined: Boolean = false, onClick: () -> Unit) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val lit = hovered || focused
    Text(
        text,
        style =
            (if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium).copy(
                textDecoration = if (lit || underlined) TextDecoration.Underline else null,
            ),
        color = if (lit) colors.onDusk else colors.onDuskMuted,
        modifier =
            Modifier.hoverable(interactions)
                .clickable(interactions, indication = null, role = Role.Button, onClick = onClick)
                .handCursor()
                .then(if (small) Modifier.heightIn(min = 48.dp).wrapContentHeight() else Modifier)
                .padding(vertical = 4.dp),
    )
}

/**
 * The bar's keyboard focus on a control with a ground of its own (the wordmark, Add activity, You): a 2dp ring in [color] a 3dp gap outside
 * its [shape], so it shows on the white pill as on the sky. Goes before the control's clip, which would cut it off.
 */
private fun Modifier.skyFocusRing(focused: Boolean, color: Color, shape: Shape): Modifier = drawBehind {
    if (!focused) return@drawBehind
    val stroke = FOCUS_RING.toPx()
    val inset = FOCUS_GAP.toPx() + stroke / 2
    val ring = Size(size.width + inset * 2, size.height + inset * 2)
    translate(-inset, -inset) { drawOutline(shape.createOutline(ring, layoutDirection, this), color, style = Stroke(stroke)) }
}

private val FOCUS_RING = 2.dp
private val FOCUS_GAP = 3.dp

/** The bar's height, under the browser's top inset. */
private val BAR_HEIGHT = 60.dp
