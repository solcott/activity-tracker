package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.detail.withSmallUnits
import io.github.solcott.activitytracker.app.layout.LayoutSizes
import io.github.solcott.activitytracker.app.ui.BesidePicture
import io.github.solcott.activitytracker.app.ui.BesidePictureGap
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.ClubBadges
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.HeaderColors
import io.github.solcott.activitytracker.app.ui.adaptive.LightPageColors
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.data.layout.ClubRidge
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic

/** What a club's header is drawn in: its [ground], the same light and dark, and the colours and skyline of its ridge. */
@Immutable
internal class ClubLook(palette: ClubHeaderPalette, val ridge: ClubRidge) {
    val ground = palette.ground.opaque()
    val far = palette.farRange.opaque()
    val middle = palette.middleRange.opaque()
    val front = palette.frontRange.opaque()
    val sun = palette.sun.opaque()

    private fun Int.opaque() = Color(this or OPAQUE)
}

/** The look of [state]'s club, known before the club has loaded. */
@Composable
internal fun rememberClubLook(state: ClubState): ClubLook {
    val dark = LocalDarkTheme.current
    val did = state.club
    return remember(did, dark) { ClubLook(ClubHeaderLook.paletteOf(did, dark), ClubHeaderLook.ridgeOf(did)) }
}

/**
 * Where a header stands in its page: how far the page's text is from the header's edges at its [start] and [end], whether a cover stands
 * [beside] the words (from 600dp), how much of the page's top its bar covers ([coveredTop]), and whether the window is [short] of room.
 */
@Immutable internal data class HeaderEdges(val start: Dp, val end: Dp, val beside: Boolean, val coveredTop: Dp, val short: Boolean)

/**
 * The club page's header (clubs/club-page, DESIGN.md "Club header"), the same on every view and for every viewer: on the club's own colour,
 * its avatar and name, its sports, place and members on one muted line, its badges, then a member's figures for this week or anyone else's
 * main action. The club's ridge closes it, or its cover photo stands alone: over the words on a phone, from the window's top under the bar,
 * and beside them from 600dp. [onTitleLayout] hears where the name is laid out, so the bar can take it once it has scrolled away.
 */
@Suppress("LongParameterList") // The club, how it looks and stands, and what it tells the page.
@Composable
internal fun ClubHeader(
    state: ClubState,
    club: ClubViewBasic,
    look: ClubLook,
    edges: HeaderEdges,
    leave: () -> Unit,
    modifier: Modifier = Modifier,
    onTitleLayout: (LayoutCoordinates) -> Unit = {},
) {
    val cover = state.cover
    HeaderColors(ground = look.ground) {
        val band = modifier.fillMaxWidth().background(look.ground).testTag(ClubHeaderTags.HEADER)
        val inset = Modifier.padding(start = edges.start, end = edges.end)
        // Under a bar in the same colour the words need little over them.
        val top = if (edges.beside || edges.coveredTop == 0.dp) BesidePictureGap else 8.dp
        when {
            cover == null ->
                Column(band) {
                    Words(state, club, edges.beside, leave, onTitleLayout, inset.padding(top = top, bottom = 4.dp))
                    ClubRidgeArt(look, state.eventToday, Modifier.fillMaxWidth().height(ridgeHeight(edges)))
                }
            edges.beside ->
                BesidePicture(
                    edges.start,
                    edges.end,
                    words = { Words(state, club, menuBeside = true, leave, onTitleLayout) },
                    picture = { height ->
                        // No taller than the words need in a short window, so the page shows under it.
                        val tall = if (edges.short) minOf(height, SHORT_COVER_HEIGHT) else height
                        ClubCover(cover, club, look, Modifier.fillMaxWidth().height(tall).clip(COVER_SHAPE))
                    },
                    band,
                )
            else ->
                Column(band) {
                    ClubCover(cover, club, look, Modifier.underBar(edges.coveredTop), shade = edges.coveredTop > 0.dp)
                    Words(state, club, menuBeside = false, leave, onTitleLayout, inset.padding(top = 18.dp, bottom = 20.dp))
                }
        }
    }
}

/** The ridge's height: less in a wide window, and least where the words need the room. */
@Composable
private fun ridgeHeight(edges: HeaderEdges): Dp =
    when {
        edges.short || LocalDensity.current.largeText -> 64.dp
        edges.beside -> 120.dp
        else -> 156.dp
    }

/** Drawn from the window's top though the page's bar covers [top] of it, which its place in the page leaves out. */
private fun Modifier.underBar(top: Dp): Modifier =
    fillMaxWidth().layout { measurable, constraints ->
        val height = CLUB_COVER_HEIGHT.roundToPx()
        val under = top.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, (height - under).coerceAtLeast(0)) { placeable.place(0, -under) }
    }

/**
 * The header's words, in the order they are read. The web's Member menu stands beside the name with room ([menuBeside]), and under a
 * phone-width header's words otherwise, where anyone else's main action is, so the name keeps the width.
 */
@Composable
private fun Words(
    state: ClubState,
    club: ClubViewBasic,
    menuBeside: Boolean,
    leave: () -> Unit,
    onTitleLayout: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val menuHere = LocalWebChrome.current != null && state.action == ClubAction.Member
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Identity(state, club, onTitleLayout, Modifier.weight(1f))
            // The web's pages have no bar to hold it (ui/web-shell).
            if (menuHere && menuBeside) MemberMenu(state, leave)
        }
        Column(Modifier.widthIn(max = LayoutSizes.HEADER_WORDS_MAX_WIDTH.dp)) {
            Badges(state, club)
            StaffOf(state)
            Figures(state)
            if (menuHere && !menuBeside) MemberMenu(state, leave, Modifier.padding(top = 16.dp))
            if (state.action != ClubAction.Member) MainAction(state, Modifier.padding(top = 16.dp))
        }
    }
}

/** The avatar beside the name and its line, or over them in large text. */
@Composable
private fun Identity(state: ClubState, club: ClubViewBasic, onTitleLayout: (LayoutCoordinates) -> Unit, modifier: Modifier = Modifier) {
    val avatar =
        @Composable {
            // Its light tone in both themes: the dark one is lost on the ground.
            LightPageColors.Provide { ClubAvatar(club, AVATAR_SIZE) }
        }
    val words =
        @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SelectableText {
                    Text(
                        club.displayName,
                        Modifier.testTag(ClubHeaderTags.NAME).semantics { heading() }.onPlaced(onTitleLayout),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                ClubPageTexts.headerLine(state)?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    if (LocalDensity.current.largeText) {
        Column(modifier, Arrangement.spacedBy(10.dp)) {
            avatar()
            words()
        }
    } else {
        Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            avatar()
            words()
        }
    }
}

/**
 * The visibility badge, an approved steward's "Steward of 14 trails", its verified domain and its identity's chips (clubs/trail-stewards),
 * then "Staff of Salt Lake County ✓ slco.gov" for a club linked to an organization account (clubs/organization-accounts).
 */
@Composable
private fun Badges(state: ClubState, club: ClubViewBasic) {
    ClubBadges(
        ClubTexts.visibility(club)?.string(),
        state.stewardBadge?.string(),
        state.domain,
        Modifier.padding(top = 10.dp),
        organizationClass = state.organizationClass,
        marks = state.identityMarks,
        name = club.displayName,
        onOpen = { did, isClub -> state.eventSink(ClubEvent.OpenOrganization(did, isClub)) },
    )
}

/** The organization account the club is staff of, opening it when it can be opened. */
@Composable
private fun StaffOf(state: ClubState) {
    val staff = state.staffOf ?: return
    val open = state.openStaffOf
    FlowRow(
        Modifier.padding(top = 10.dp)
            .then(if (open == null) Modifier else Modifier.clickable(role = Role.Button) { state.eventSink(open) }),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            staff.string(),
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = if (open == null) null else TextDecoration.Underline,
        )
        state.staffOfDomain?.let { DomainBadge(it, organizationClass = state.staffOfClass) }
    }
}

/** This week's members, activities and distance, a step under the name; nothing for a visitor or when nothing counted. */
@Composable
private fun Figures(state: ClubState) {
    if (!state.isMember) return
    val figures = ClubPageTexts.weekFigures(state.week?.total, state.week?.sport, LocalUnitSystem.current)
    if (figures.isEmpty()) return
    val columns = if (LocalDensity.current.largeText) 2 else COLUMNS
    val style = MaterialTheme.typography.headlineSmall
    val unit = SpanStyle(fontSize = style.fontSize * UNIT_SCALE, fontWeight = FontWeight.Normal)
    Column(Modifier.padding(top = 16.dp).testTag(ClubHeaderTags.FIGURES), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            ClubPageTexts.weekHeading.string(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        figures.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { AppStat(withSmallUnits(it.value.string(), unit), it.label.string(), Modifier.weight(1f), valueStyle = style) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The header's test tags. */
internal object ClubHeaderTags {
    const val HEADER = "clubHeader"
    const val NAME = "clubName"
    const val FIGURES = "clubFigures"
    const val RIDGE = "clubRidge"
    const val RIDGE_WITH_SUN = "clubRidgeWithSun"
    const val COVER = "clubCover"
    const val NO_COVER = "clubCoverFailed"
}

/** How tall a phone's cover is, counted from the window's top. */
internal val CLUB_COVER_HEIGHT = 252.dp
/** Its height beside the words in a window under 500dp tall. */
private val SHORT_COVER_HEIGHT = 160.dp
private val COVER_SHAPE = RoundedCornerShape(12.dp)
private val AVATAR_SIZE = 64.dp
private const val COLUMNS = 3

/** A unit beside its value, as the activity header's figures set it. */
private const val UNIT_SCALE = 0.6f

private const val OPAQUE = 0xFF shl 24

/** Text set at 150% or more, where words need the header's whole width. */
private val Density.largeText: Boolean
    get() = fontScale >= 1.5f
