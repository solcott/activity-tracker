package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Shape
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
import io.github.solcott.activitytracker.app.identity.IdentityMarks
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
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
        trailing = {
            when {
                trailing != null -> trailing()
                else ->
                    ClubRowTexts.rowStatus(club, kind)?.let { StatusBadge(it) }
                        ?: ClubRowTexts.rowBadge(club, kind)?.let { MarkBadge(it.string()) }
            }
        },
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
 * A club as one line at the top of its page (DESIGN.md "Club identity row"): the 40px club avatar with [ClubRow]'s corners, the name in
 * semibold, and a muted [line] with the place and member count, an approved steward's [domain] and [steward] badges under it, then
 * [trailing], the page's main action (the Member menu). The text reads as one element, [spoken] ("Lone Peak Riders, Draper, Utah, 37
 * members"); the action stays a control of its own.
 */
@Composable
fun ClubIdentityRow(
    club: ClubViewBasic,
    line: String?,
    spoken: String?,
    modifier: Modifier = Modifier,
    domain: String? = null,
    steward: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clearAndSetSemantics { spoken?.let { contentDescription = it } },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClubAvatar(club, CLUB_AVATAR)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    club.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                line?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // An approved steward's "Steward of 14 trails" and verified domain (clubs/trail-stewards), as the full header shows them.
                ClubBadges(visibility = null, steward = steward, domain = domain, Modifier.padding(top = 2.dp))
            }
        }
        trailing()
    }
}

/**
 * A club's avatar in a rounded square (12px corners at 40px), loaded from its URL over the club's initial, which sits on a quiet tone
 * picked from its DID (`ClubRowTexts.avatarTone`) while the picture loads, fails or is missing. Decorative: the name is always beside it.
 */
@Composable
fun ClubAvatar(club: ClubViewBasic, size: Dp, modifier: Modifier = Modifier) =
    ClubAvatar(club.did.value, club.displayName, club.avatar, size, modifier)

/** [ClubAvatar] for the club [did] named [name], where only those are at hand (a trail's steward line). */
@Composable
fun ClubAvatar(did: String, name: String, avatar: String?, size: Dp, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < HALF
    val tone = Color(OPAQUE or ClubRowTexts.avatarRgbOf(did, dark))
    Box(
        modifier.size(size).clip(clubAvatarShape(size)).background(tone),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            avatarInitial(name).string(),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
        avatar?.let { url ->
            AsyncImage(url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** A club row's avatar size. */
val CLUB_AVATAR = 40.dp

/** A club avatar's rounded square at [size]: its corners 0.3 of its side, 12px at 40px. */
fun clubAvatarShape(size: Dp): Shape = RoundedCornerShape(size * CORNER_RATIO)

/** The corners' share of the avatar's side: 12px at 40px. */
private const val CORNER_RATIO = 0.3f

private const val HALF = 0.5f

/** The alpha bits that make a 0xRRGGBB tone opaque. */
private const val OPAQUE = 0xFF shl 24

/**
 * [count] club rows in one card, split by hairlines, each filling it (DESIGN.md "Card rows"), under [title] when given ("Your clubs (4)",
 * "Near you (8)"), inset 16dp as a list's sections are. The row at each index is drawn by [row], a [ClubRow] at its default placement.
 */
@Composable
fun ClubRowsCard(title: String?, count: Int, modifier: Modifier = Modifier, row: @Composable (Int) -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        title?.let { AppSectionHeader(it) }
        AppStripCard(0 until count) { index, _ -> row(index) }
    }
}

/**
 * A club's badges, in the one order every club header shows them: its [visibility], an approved steward's "Steward of 14 trails" and its
 * verified [domain], then the identity [marks] ([IdentityMarkBadges], whose verified sheet names [name]). Wrapping, so a badge moves under
 * the others rather than being squeezed beside them; nothing when there are none.
 */
@Composable
fun ClubBadges(
    visibility: String?,
    steward: String?,
    domain: String?,
    modifier: Modifier = Modifier,
    organizationClass: String? = null,
    marks: IdentityMarks = IdentityMarks(),
    name: String = "",
    onOpen: ((did: String, isClub: Boolean) -> Unit)? = null,
) {
    val anyBadge = listOfNotNull(visibility, steward, domain).isNotEmpty()
    if (!anyBadge && !marks.showsAny) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        visibility?.let { MarkBadge(it) }
        steward?.let { MarkBadge(it) }
        domain?.let { DomainBadge(it, organizationClass = organizationClass) }
        // The club page's verified, paused and Name reserved chips (identity/outside-verifications, identity/reserved-names).
        IdentityMarkBadges(marks, name, club = true, onOpen = onOpen)
    }
}
