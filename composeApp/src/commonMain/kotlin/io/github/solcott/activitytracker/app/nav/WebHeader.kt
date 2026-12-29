package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.InboxMark
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeTitle
import io.github.solcott.activitytracker.app.ui.adaptive.WebDocumentTitle
import io.github.solcott.activitytracker.app.ui.adaptive.collectIsFocusVisibleAsState
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeColors
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin
import io.github.solcott.activitytracker.app.ui.adaptive.withoutFocus
import io.github.solcott.activitytracker.app.ui.inboxMark
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.feed_add
import io.github.solcott.activitytracker.composeApp.resources.feed_add_manual
import io.github.solcott.activitytracker.composeApp.resources.feed_import
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** What the web shell's bar holds (ui/web-shell): signed in, the destinations and the athlete's actions; signed out, the way in. */
@Stable
internal sealed interface WebHeaderMode {
    /** Feed, Search and Clubs, the shown page's title, Add activity ([shellAdd]'s menu) and You. */
    @Stable
    class SignedIn(
        val current: TopLevelDestination?,
        val select: (TopLevelDestination) -> Unit,
        val navigator: Navigator,
        val shellAdd: ShellAdd,
        /** What the athlete's Inbox holds, which You (or the compact bar's menu, which You is in) is marked with. */
        val inbox: InboxCounts = InboxCounts(),
    ) : WebHeaderMode

    /** The front page's bar: Sign in, and Create an account as the white pill; [home] is the mark's, back to the page's top. */
    @Stable
    class SignedOut(
        val home: () -> Unit,
        val signIn: () -> Unit,
        val createAccount: () -> Unit,
        /** While sign-in finishes, the bar is the mark alone. */
        val signingIn: () -> Boolean = { false },
    ) : WebHeaderMode
}

/**
 * The web shell's bar (ui/web-shell), pinned over every page. Signed in ([WebHeaderMode.SignedIn]): the wordmark, Feed, Search and Clubs,
 * the shown page's title once its heading has scrolled under it ([WebChromeTitle]), then Add activity and You; in a [compact] window, the
 * wordmark, Add and a menu of the destinations. Signed out ([WebHeaderMode.SignedOut]): the wordmark, Sign in as a white link and Create an
 * account as the white pill where Add activity and You go; in a [compact] window, the wordmark and a Sign in pill. It casts a shadow once
 * the page's sky has gone, since the page then passes under it. It also names the browser tab after the shown page ([WebDocumentTitle]).
 */
@Composable
internal fun WebHeader(mode: WebHeaderMode, chrome: WebChrome, compact: Boolean, modifier: Modifier = Modifier) {
    WebDocumentTitle(chrome)
    val colors = webChromeColors()
    val shadow = 6.dp
    Box(
        modifier
            .testTag(WebHeaderTags.BAR)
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
                Modifier.widthIn(max = WebChromeMaxWidth)
                    .fillMaxWidth()
                    .height(WEB_BAR_HEIGHT)
                    .padding(horizontal = webChromeMargin(compact)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (mode) {
                    is WebHeaderMode.SignedIn -> SignedInBar(mode, chrome, compact)
                    is WebHeaderMode.SignedOut -> SignedOutBar(mode, compact)
                }
            }
        }
    }
}

@Composable
private fun RowScope.SignedInBar(mode: WebHeaderMode.SignedIn, chrome: WebChrome, compact: Boolean) {
    val current = mode.current
    val select = mode.select
    Wordmark(onClick = { select(TopLevelDestination.Feed) })
    if (compact) {
        Spacer(Modifier.weight(1f))
        AddActivity(mode.navigator, mode.shellAdd, compact = true)
        DestinationMenu(current, mode.inbox, select)
    } else {
        Spacer(Modifier.size(28.dp))
        Row(Modifier.fillMaxHeight()) {
            listOf(TopLevelDestination.Feed, TopLevelDestination.Explore, TopLevelDestination.Clubs).forEach { destination ->
                HeaderLink(destination.title.string(), destination == current) { select(destination) }
            }
        }
        Spacer(Modifier.size(12.dp))
        // Takes all the room between the links and the actions, so a long title ellipsizes only when it must.
        Box(Modifier.weight(1f)) { WebChromeTitle(chrome) }
        Spacer(Modifier.size(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AddActivity(mode.navigator, mode.shellAdd, compact = false)
            YouButton(current == TopLevelDestination.You, mode.inbox) { select(TopLevelDestination.You) }
        }
    }
}

/** The peak mark and the app's name, which open the feed. */
@Composable
internal fun Wordmark(onClick: () -> Unit) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusVisibleAsState()
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.skyFocusRing(focused, colors.onSky, shape)
            .clip(shape)
            .indication(interactions.withoutFocus(), LocalIndication.current)
            .clickable(interactions, indication = null, role = Role.Button, onClick = onClick)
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
    val focused by interactions.collectIsFocusVisibleAsState()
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
    val focused by interactions.collectIsFocusVisibleAsState()
    Box {
        Row(
            Modifier.skyFocusRing(focused, colors.onSky, CircleShape)
                .clip(CircleShape)
                .background(colors.onSky)
                // A white ripple would vanish on the white pill: it presses in the sky's violet.
                .indication(interactions.withoutFocus(), ripple(color = colors.sky))
                .clickable(interactions, indication = null, role = Role.Button, onClick = { add.expanded = true })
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

/** You: a ring around the person glyph, solid while the profile is shown, marked while the [inbox] holds something. */
@Composable
private fun YouButton(selected: Boolean, inbox: InboxCounts, onClick: () -> Unit) {
    val colors = webChromeColors()
    val label = TopLevelDestination.You.spoken(inbox).string()
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusVisibleAsState()
    Box(
        Modifier.size(36.dp)
            .skyFocusRing(focused, colors.onSky, CircleShape)
            .inboxMark(InboxMark(colors.onSky, colors.sky).takeIf { inbox.total > 0 })
            .clip(CircleShape)
            .background(colors.onSky.copy(alpha = 0.16f))
            .border(2.dp, if (selected) colors.onSky else colors.onSky.copy(alpha = 0.5f), CircleShape)
            .indication(interactions.withoutFocus(), LocalIndication.current)
            .clickable(interactions, indication = null, role = Role.Tab, onClick = onClick)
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

/** A compact bar's menu of every destination, the current one checked; it's marked, and You says why, while the [inbox] holds something. */
@Composable
private fun DestinationMenu(current: TopLevelDestination?, inbox: InboxCounts, select: (TopLevelDestination) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val titles = TopLevelDestination.entries.map { it.spoken(inbox).string() }
    val colors = webChromeColors()
    val menu = TopLevelDestination.withInbox(AppText.named("nav_menu"), inbox).string()
    Box {
        AppIconButton(
            AppIcon.Menu,
            menu,
            { open = true },
            Modifier.inboxMark(InboxMark(colors.onSky, colors.sky).takeIf { inbox.total > 0 }),
        )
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

/** The header, and its signed-out actions, as tests find them. */
internal object WebHeaderTags {
    const val BAR = "web-header"
    const val SIGN_IN = "web-header-sign-in"
    const val CREATE_ACCOUNT = "web-header-create-account"
}

/**
 * The bar's keyboard focus on a control with a ground of its own (the wordmark, Add activity, You): a 2dp ring in [color] a 3dp gap outside
 * its [shape], so it shows on the white pill as on the sky. Goes before the control's clip, which would cut it off.
 */
internal fun Modifier.skyFocusRing(focused: Boolean, color: Color, shape: Shape): Modifier = drawBehind {
    if (!focused) return@drawBehind
    val stroke = FOCUS_RING.toPx()
    val inset = FOCUS_GAP.toPx() + stroke / 2
    val ring = Size(size.width + inset * 2, size.height + inset * 2)
    translate(-inset, -inset) { drawOutline(shape.createOutline(ring, layoutDirection, this), color, style = Stroke(stroke)) }
}

private val FOCUS_RING = 2.dp
private val FOCUS_GAP = 3.dp

/** The bar's height, under the browser's top inset. */
internal val WEB_BAR_HEIGHT = 60.dp
