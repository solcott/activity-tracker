package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.avatarInitial
import io.github.solcott.activitytracker.app.club.ClubRowKind
import io.github.solcott.activitytracker.app.club.ClubRowTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic

/**
 * A club in a list (Your clubs, Discover, the Inbox's invites; DESIGN.md "Club row"), drawn like a person row: a 40px avatar with 12px
 * corners, so a club never reads as a person's round avatar; the name in semibold, up to two lines; one muted line `ClubRowTexts.rowLine`
 * chooses for its [kind] (ranked by distance when [ranked]); and a neutral badge with the role or Pending. The whole row opens the club and
 * reads as one element: name, badge, line.
 *
 * [trailing] takes the badge's place where the list has its own control (a declined invite's Accept), which stays reachable on its own.
 * [placement] is the list's ([HighlightPlacement.Gutter]) or, inside a card of rows, the card's ([HighlightPlacement.Fill]).
 */
@Composable
@Suppress("LongParameterList") // The club, what list it's in, its click, and where its highlight sits.
fun ClubRow(
    club: ClubViewBasic,
    kind: ClubRowKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placement: HighlightPlacement = HighlightPlacement.Fill,
    ranked: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val units = LocalUnitSystem.current
    val label = ClubRowTexts.rowLabel(club, kind, units, ranked).string()
    // The text wraps before the badge at any text size, and a long name ends in an ellipsis.
    AppItemRow(
        title = {
            Text(
                club.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        // One element (design D9): what the row says, and opening it; a row with a control of its own keeps it reachable.
        modifier =
            if (trailing != null) {
                modifier
            } else {
                modifier.clearAndSetSemantics {
                    contentDescription = label
                    onClick {
                        onClick()
                        true
                    }
                }
            },
        onClick = onClick,
        placement = placement,
        leading = { ClubAvatar(club, CLUB_AVATAR) },
        trailing = { if (trailing != null) trailing() else ClubRowTexts.rowBadge(club, kind)?.let { MarkBadge(it.string()) } },
    ) {
        Text(
            ClubRowTexts.rowLine(club, kind, units, ranked).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A club's avatar in a rounded square (12px corners at 40px), loaded from its URL over the club's initial, which sits on a quiet tone
 * picked from its DID (`ClubRowTexts.avatarTone`) while the picture loads, fails or is missing. Decorative: the name is always beside it.
 */
@Composable
fun ClubAvatar(club: ClubViewBasic, size: Dp, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < HALF
    val tone = clubTone(ClubRowTexts.avatarTone(club), dark)
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * CORNER_RATIO)).background(tone),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            avatarInitial(club.displayName).string(),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
        club.avatar?.let { url ->
            AsyncImage(url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** A club row's avatar size. */
val CLUB_AVATAR = 40.dp

/** The corners' share of the avatar's side: 12px at 40px. */
private const val CORNER_RATIO = 0.3f

private const val HALF = 0.5f

/**
 * The quiet tones a club's initial sits on, low in chroma so none reads as violet (kept for actions) or amber (likes): sage, sand, slate
 * and clay, a light and a dark of each. iOS's `ClubAvatar` holds the same values.
 */
private fun clubTone(tone: Int, dark: Boolean): Color {
    val (light, night) = CLUB_TONES[tone.mod(CLUB_TONES.size)]
    return Color(if (dark) night else light)
}

private val CLUB_TONES =
    listOf(
        0xFFDDE6DA to 0xFF33402F, // sage
        0xFFEDE3D2 to 0xFF473D2C, // sand
        0xFFDCE2EA to 0xFF2E3846, // slate
        0xFFEBDCD6 to 0xFF46332C, // clay
    )

/**
 * [count] club rows in one card, split by hairlines, each filling it (DESIGN.md "Card rows"), under [title] when given ("Your clubs (4)",
 * "Near you (8)"), inset 16dp as a list's sections are. The row at each index is drawn by [row], a [ClubRow] at its default placement.
 */
@Composable
fun ClubRowsCard(title: String?, count: Int, modifier: Modifier = Modifier, row: @Composable (Int) -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        title?.let { AppSectionHeader(it) }
        AppStripCard {
            repeat(count) { index ->
                if (index > 0) AppStripDivider()
                row(index)
            }
        }
    }
}
