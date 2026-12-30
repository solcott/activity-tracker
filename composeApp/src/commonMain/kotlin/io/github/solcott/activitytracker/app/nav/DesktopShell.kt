package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.text.InboxCountTexts
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.InboxMark
import io.github.solcott.activitytracker.app.ui.YouAvatar
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTooltip
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChromeActions
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChromeTitle
import io.github.solcott.activitytracker.app.ui.adaptive.FocusRing
import io.github.solcott.activitytracker.app.ui.adaptive.HeaderColors
import io.github.solcott.activitytracker.app.ui.adaptive.PageHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddSplitButton
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.shellColors
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_back
import io.github.solcott.activitytracker.composeApp.resources.desktop_club_unread
import io.github.solcott.activitytracker.composeApp.resources.desktop_forward
import io.github.solcott.activitytracker.composeApp.resources.desktop_hide_sidebar
import io.github.solcott.activitytracker.composeApp.resources.desktop_search_hint
import io.github.solcott.activitytracker.composeApp.resources.desktop_shortcut_tooltip
import io.github.solcott.activitytracker.composeApp.resources.desktop_show_sidebar
import io.github.solcott.activitytracker.composeApp.resources.desktop_your_clubs
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop's dusk panel (ui/app-shell): rounded and inset from the window's edges, the destinations with the selected one a violet pill,
 * then Your clubs, each opening its club's page and showing its unread discussion count. In [PanelForm.Icons] the same as a column of
 * icons, named by tooltips. Its top leaves the traffic lights their room under macOS's transparent title bar.
 */
@Suppress("LongParameterList") // The shell's state the panel shows, each passed in.
@Composable
internal fun DesktopPanel(
    form: PanelForm,
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    avatarUrl: String?,
    inbox: InboxCounts,
    clubs: ImmutableList<SidebarClub>,
    openClub: (String) -> Unit,
    titleBarHeight: Dp,
    modifier: Modifier = Modifier,
) {
    if (form == PanelForm.Hidden) return
    val colors = shellColors()
    val expanded = form == PanelForm.Expanded
    val shape = RoundedCornerShape(PANEL_CORNER)
    Column(
        modifier
            .padding(PANEL_INSET)
            .width(if (expanded) PANEL_WIDTH else PANEL_ICONS_WIDTH)
            .fillMaxHeight()
            .clip(shape)
            .background(colors.dusk)
            .then(if (LocalDarkTheme.current) Modifier.border(1.dp, colors.hairline, shape) else Modifier)
            .testTag(PANEL_TAG)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (expanded) 10.dp else 8.dp)
            .padding(top = 14.dp + titleBarHeight, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onDusk) {
            TopLevelDestination.entries.forEach { destination ->
                DestinationRow(destination, destination == current, expanded, avatarUrl, inbox) { select(destination) }
            }
            if (clubs.isNotEmpty()) {
                if (expanded) {
                    Text(
                        stringResource(Res.string.desktop_your_clubs),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = colors.onDusk.copy(alpha = SECTION_ALPHA),
                        modifier = Modifier.padding(start = 10.dp, top = 16.dp, bottom = 6.dp),
                    )
                } else {
                    HorizontalDivider(Modifier.width(32.dp).padding(vertical = 10.dp), color = colors.onDusk.copy(alpha = DIVIDER_ALPHA))
                }
                clubs.forEach { club ->
                    val unread = club.unread?.takeIf { it > 0 }
                    val label = unread?.let { pluralStringResource(Res.plurals.desktop_club_unread, it, club.name, it) } ?: club.name
                    PanelRow(
                        club.name,
                        selected = false,
                        expanded,
                        onClick = { openClub(club.did) },
                        label = label,
                        badge = unread?.toString(),
                    ) {
                        ClubAvatar(club.did, club.name, club.avatar, PANEL_ICON)
                    }
                }
            }
        }
    }
}

/** One destination in the panel. You's count shows as a club's does in the named panel, and as the picture's own dot in the icon column. */
@Suppress("LongParameterList") // The panel's state one row shows.
@Composable
private fun DestinationRow(
    destination: TopLevelDestination,
    selected: Boolean,
    expanded: Boolean,
    avatarUrl: String?,
    inbox: InboxCounts,
    onClick: () -> Unit,
) {
    val colors = shellColors()
    val name = destination.title.string()
    val isYou = destination == TopLevelDestination.You
    PanelRow(
        name,
        selected,
        expanded,
        onClick = onClick,
        label = destination.spoken(inbox).string(),
        badge = InboxCountTexts.text(inbox)?.takeIf { isYou && expanded }?.string(),
    ) {
        if (isYou) {
            YouAvatar(
                avatarUrl,
                selected,
                ring = colors.onDusk,
                size = PANEL_ICON,
                mark = InboxMark(colors.onDusk, colors.dusk).takeIf { !expanded && inbox.total > 0 },
            )
        } else {
            PlatformIcon(
                destination.icon,
                null,
                filled = selected,
                tint = if (selected) colors.onDusk else colors.barPast,
                size = PANEL_ICON,
            )
        }
    }
}

/**
 * A row of the panel, 32dp tall: [icon] then [name] and, for a club or You, its [badge] count; in the icon column, the icon alone with
 * [name] in a tooltip and a dot for the badge. Hovered rows lighten, and the selected one is the violet pill.
 */
@Suppress("LongParameterList") // A row's parts.
@Composable
private fun PanelRow(
    name: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    label: String = name,
    badge: String? = null,
    icon: @Composable () -> Unit,
) {
    val colors = shellColors()
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val ground =
        when {
            selected -> colors.selected
            hovered -> colors.onDusk.copy(alpha = HOVER_ALPHA)
            else -> Color.Transparent
        }
    val row: @Composable () -> Unit = {
        Row(
            Modifier.then(if (expanded) Modifier.fillMaxWidth() else Modifier.size(PANEL_ICON_ROW))
                .height(if (expanded) PANEL_ROW else PANEL_ICON_ROW)
                .clip(PANEL_ROW_SHAPE)
                .background(ground)
                .hoverable(hover)
                // No ripple, but keyboard focus's ring, in the panel's own ink on its dusk.
                .selectable(
                    selected,
                    interactionSource = hover,
                    indication = FocusRing.ringOnly(PANEL_ROW_SHAPE, colors.onDusk, colors.dusk),
                    role = Role.Tab,
                    onClick = onClick,
                )
                .handCursor()
                .semantics { contentDescription = label }
                .padding(horizontal = if (expanded) 10.dp else 0.dp),
            horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                icon()
                if (!expanded && badge != null) {
                    Box(Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape).background(colors.barPast))
                }
            }
            if (expanded) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
                    color = if (selected) colors.onDusk else colors.onDusk.copy(alpha = ROW_TEXT_ALPHA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                badge?.let { count ->
                    Text(
                        count,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onDusk,
                        // Neutral on dusk: violet is the selected destination's and Add's.
                        modifier =
                            Modifier.clip(CircleShape)
                                .background(colors.onDusk.copy(alpha = COUNT_ALPHA))
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
    if (expanded) row() else AppTooltip(name, beside = true) { row() }
}

/**
 * Desktop's unified toolbar (ui/app-shell, ui/desktop-window): the sidebar button, Back and Forward, the shown page's title once its large
 * title has scrolled away and its actions, the search field (⌘F; Return opens Find athletes with the query) and Add activity. Its empty
 * space is the window's title bar on macOS ([DesktopWindow.titleBarArea]).
 */
@Suppress("LongParameterList") // The shell's state and commands the toolbar shows, each passed in.
@Composable
internal fun DesktopToolbar(
    chrome: DesktopChrome,
    window: DesktopWindow,
    commands: DesktopCommands,
    shellAdd: ShellAdd,
    addLabel: String,
    addItems: ImmutableList<AppMenuItem>,
    onSearch: (String) -> Unit,
    startInset: Dp,
    modifier: Modifier = Modifier,
) {
    // Over a page's violet header, or a club's in its own colour, the toolbar is drawn in it, and turns back to the page's once the header
    // has gone.
    val onHeader = chrome.page?.header == PageHeader.UnderBar
    HeaderColors(onHeader, chrome.page?.ground) {
        val ground = if (onHeader) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier
        ToolbarRow(chrome, window, commands, shellAdd, addLabel, addItems, onSearch, startInset, modifier.then(ground))
    }
}

/** The toolbar's buttons, title, actions and search over its hairline. */
@Suppress("LongParameterList") // The toolbar's own, handed on.
@Composable
private fun ToolbarRow(
    chrome: DesktopChrome,
    window: DesktopWindow,
    commands: DesktopCommands,
    shellAdd: ShellAdd,
    addLabel: String,
    addItems: ImmutableList<AppMenuItem>,
    onSearch: (String) -> Unit,
    startInset: Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().testTag(TOOLBAR_TAG)) {
        Row(
            Modifier.fillMaxWidth().height(TOOLBAR_HEIGHT).padding(start = TOOLBAR_PADDING + startInset, end = TOOLBAR_PADDING),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sidebar = stringResource(if (window.sidebarHidden) Res.string.desktop_show_sidebar else Res.string.desktop_hide_sidebar)
            ToolbarButton(AppIcon.Sidebar, sidebar, window.shortcut("S", alt = true), commands, DesktopCommand.ToggleSidebar)
            ToolbarButton(AppIcon.ChevronBack, stringResource(Res.string.action_back), window.shortcut("["), commands, DesktopCommand.Back)
            ToolbarButton(
                AppIcon.Chevron,
                stringResource(Res.string.desktop_forward),
                window.shortcut("]"),
                commands,
                DesktopCommand.Forward,
            )
            DesktopChromeTitle(chrome, Modifier.padding(start = 6.dp).widthIn(max = TITLE_MAX))
            Box(Modifier.weight(1f).fillMaxHeight()) {
                // The window's title bar on macOS: dragging its empty space moves the window, and a double click zooms it.
                Spacer(Modifier.fillMaxSize().then(window.titleBarArea))
                // The search field shrinks before anything else, and the actions keep to the end, whatever room is left.
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DesktopChromeActions(chrome)
                    ToolbarSearchField(window, onSearch, Modifier.weight(1f, fill = false))
                    ShellAddSplitButton(
                        addLabel,
                        { commands.run(DesktopCommand.NewActivity) },
                        addItems,
                        Modifier.padding(start = 6.dp),
                        shellAdd,
                    )
                }
            }
        }
        HorizontalDivider(thickness = TOOLBAR_HAIRLINE, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = HAIRLINE_ALPHA))
    }
}

/** A toolbar button running [command], disabled while the command is, with a tooltip naming it and its [shortcut]. */
@Suppress("LongParameterList") // A button's parts.
@Composable
private fun RowScope.ToolbarButton(icon: AppIcon, name: String, shortcut: String, commands: DesktopCommands, command: DesktopCommand) {
    AppTooltip(stringResource(Res.string.desktop_shortcut_tooltip, name, shortcut)) {
        AppIconButton(icon, name, { commands.run(command) }, Modifier.handCursor(), enabled = commands.isEnabled(command))
    }
}

/**
 * The toolbar's search field: "Find athletes" and its shortcut, a field of the shell's own; Return opens Find athletes with the query
 * ([onSearch]) and empties the field.
 */
@Composable
private fun ToolbarSearchField(window: DesktopWindow, onSearch: (String) -> Unit, modifier: Modifier = Modifier) {
    val query = rememberTextFieldState()
    val hint = stringResource(Res.string.desktop_search_hint)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        state = query,
        modifier =
            modifier
                .width(SEARCH_WIDTH)
                .focusRequester(window.searchFocus)
                .semantics { contentDescription = hint }
                .testTag(SEARCH_FIELD_TAG),
        textStyle = style,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        onKeyboardAction = {
            val text = query.text.trim().toString()
            if (text.isNotEmpty()) {
                onSearch(text)
                query.clearText()
            }
        },
        decorator = { field ->
            Row(
                Modifier.height(SEARCH_HEIGHT)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = SEARCH_GROUND_ALPHA))
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlatformIcon(AppIcon.Search, null, tint = muted, size = 15.dp)
                Box(Modifier.weight(1f)) {
                    if (query.text.isEmpty()) {
                        Text(
                            hint,
                            style = style.copy(color = muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
                Text(window.shortcut("F"), style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
            }
        },
    )
}

/** From this width the panel shows named; under it, as icons (Material's expanded window class). */
internal val PANEL_EXPANDED_MIN = 840.dp

/** The width the panel takes from the window in [form], its margins included. */
internal fun panelRoom(form: PanelForm): Dp =
    when (form) {
        PanelForm.Hidden -> 0.dp
        PanelForm.Icons -> PANEL_ICONS_WIDTH + PANEL_INSET * 2
        PanelForm.Expanded -> PANEL_WIDTH + PANEL_INSET * 2
    }

private val PANEL_WIDTH = 220.dp
private val PANEL_ICONS_WIDTH = 64.dp
private val PANEL_INSET = 10.dp
private val PANEL_CORNER = 14.dp
private val PANEL_ROW = 32.dp
private val PANEL_ROW_SHAPE = RoundedCornerShape(8.dp)
private val PANEL_ICON_ROW = 44.dp
private val PANEL_ICON = 19.dp
private val TOOLBAR_HEIGHT = 52.dp

/** The hairline under the toolbar. */
private val TOOLBAR_HAIRLINE = 1.dp

/** The height the toolbar takes from the window, its hairline included. */
internal val TOOLBAR_ROOM = TOOLBAR_HEIGHT + TOOLBAR_HAIRLINE
private val TOOLBAR_PADDING = 10.dp
private val TITLE_MAX = 360.dp
private val SEARCH_WIDTH = 290.dp
private val SEARCH_HEIGHT = 30.dp
private const val SEARCH_GROUND_ALPHA = 0.05f
private const val HOVER_ALPHA = 0.08f
private const val ROW_TEXT_ALPHA = 0.82f
private const val SECTION_ALPHA = 0.55f
private const val COUNT_ALPHA = 0.18f
private const val HAIRLINE_ALPHA = 0.35f
private const val DIVIDER_ALPHA = 0.16f

/** macOS's title bar, which the window's content runs under: the traffic lights' row. */
val MAC_TITLE_BAR_HEIGHT = 28.dp

/** Room at the toolbar's start for the traffic lights while the panel, which holds them otherwise, is hidden. */
internal val TRAFFIC_LIGHTS_WIDTH = 72.dp

/** The desktop panel's, toolbar's and search field's test tags. */
internal const val PANEL_TAG = "desktopPanel"
internal const val TOOLBAR_TAG = "desktopToolbar"
internal const val SEARCH_FIELD_TAG = "desktopSearch"
