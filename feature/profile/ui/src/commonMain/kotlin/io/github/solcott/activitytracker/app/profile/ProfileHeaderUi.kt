package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.countryName
import io.github.solcott.activitytracker.app.ui.handleLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The profile's header: who the athlete is (avatar, name, handle and what's between you), the labels' notices, their bio and sports, the
 * counts, one row of actions, and the details this viewer may see in the About card.
 */
@Composable
internal fun ProfileHeader(state: ProfileState, retry: () -> Unit, modifier: Modifier = Modifier) {
    val profile = state.profile ?: return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // The activities show their own refresh below; the header's shows here only when they don't.
        RefreshStatus(state.content, UiError.Kind.LoadProfile, retry, showProgress = state.blocking)
        state.error?.let { ErrorText(it) }
        Identity(state, profile)
        ModerationNotice(ModerationDecision.of(profile.labels, null, state.isSelf), state.isSelf)
        state.bio?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        Sports(state.sports.toImmutableList())
        Counts(state.counts.toImmutableList(), state.eventSink)
        ProfileActionsRow(state)
        About(state)
    }
}

/** The avatar beside the athlete's name over their handle, and the badges saying they follow you or approve followers. */
@Composable
private fun Identity(state: ProfileState, profile: ProfileView) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(
            profile.avatar,
            profile.shownName,
            AVATAR_SIZE,
            blur = state.avatarBlur,
            onReveal = { state.revealed.eventSink(profile.did.value) },
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                ProfileTexts.title(profile).string(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            // The handle repeats the name when there's no display name; it then says nothing new.
            if (profile.displayName != null) {
                Text(
                    handleLabel(profile.handle.value),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.followsYou || state.approvesFollowers) {
                FlowRow(
                    Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.followsYou) Badge(ProfileTexts.followsYou.string())
                    if (state.approvesFollowers) Badge(ProfileTexts.approvesFollowers.string(), AppIcon.Lock)
                }
            }
        }
    }
}

/** A small tonal label about the athlete: "Follows you", or a lock and "Approves followers". */
@Composable
private fun Badge(text: String, icon: AppIcon? = null) {
    Row(
        Modifier.clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { PlatformIcon(it, null, size = 14.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The sports the athlete lists, each its icon and name in a hairline pill; nothing when they list none. */
@Composable
private fun Sports(sports: ImmutableList<ProfileSport>) {
    if (sports.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sports.forEach { sport ->
            SportPill(sport.label.string(), { ActivityTypeIcon(sport.type, it, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
        }
    }
}

/**
 * A sport as the profile lists it: its [icon] (given the icon's size) and [label] in a hairline pill. With [onClick] the pill is a button
 * (edit profile's, which open the sports sheet), its press layer clipped to the pill.
 */
@Composable
internal fun SportPill(
    label: String,
    icon: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            // Clipped only when it's a button, so its press layer stays in the pill; the profile's pills draw as they always have.
            .then(
                if (onClick != null) {
                    Modifier.clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/**
 * The counts, each figure set larger and heavier than its label (numbers lead), in three equal columns split by hairlines; followers and
 * following open their lists.
 */
@Composable
private fun Counts(counts: ImmutableList<ProfileCount>, eventSink: (ProfileEvent) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        counts.forEachIndexed { index, count ->
            if (index > 0)
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp).background(MaterialTheme.colorScheme.outlineVariant))
            val event = count.event
            Column(
                Modifier.weight(1f)
                    .then(
                        if (event == null) {
                            Modifier.padding(AppHighlightInsetPadding)
                        } else {
                            Modifier.highlight().clickable(role = Role.Button) { eventSink(event) }.highlightInset()
                        },
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(count.figure.string(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    count.label.string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The details this viewer may see under their heading, a row each with the label over the value. On the athlete's own profile each says who
 * may see it, with a note under the card; nothing shows when there are no details.
 */
@Composable
private fun About(state: ProfileState) {
    val clock = LocalClock.current
    val now = remember { clock.now() }
    val units = LocalUnitSystem.current
    val country = state.profile?.details?.location?.country?.let { countryName(it) }
    val rows = remember(state.profile, state.ownVisibility, state.isSelf, now, units, country) { state.aboutRows(now, units, country) }
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(ProfileTexts.about.string())
        AppCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                rows.forEachIndexed { index, fact ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    FactRow(fact)
                }
            }
        }
        if (rows.any { it.audience != null }) {
            AppSectionFooter(ProfileTexts.aboutOwnNote.string())
        }
    }
}

/**
 * One About row, laid out as edit profile's detail strips: the label over the value, and on the athlete's own profile who may see it at the
 * trailing end.
 */
@Composable
private fun FactRow(fact: ProfileFact) {
    Row(
        // One stop for a screen reader: the label, the value and who may see it.
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(fact.label.string(), style = MaterialTheme.typography.bodyLarge)
            Text(fact.value.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        fact.audience?.let { AudienceMark(it.string(), fact.audienceDescription?.string(), fact.audiencePublic) }
    }
}

/**
 * Who may see a detail, as the athlete's own views mark it: a globe and "Public", or a lock and "Followers", "Mutuals" or "Only me". The
 * word sits in a box as wide as the widest mark's, so down a card the icons line up in one column and the words start at the same edge.
 * [description] ("Visible to: Followers") stands for the visible word, so a screen reader reads it once.
 */
@Composable
internal fun AudienceMark(audience: String, description: String?, public: Boolean, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clearAndSetSemantics { contentDescription = description ?: audience },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(if (public) AppIcon.Public else AppIcon.Lock, null, size = 14.dp, tint = color)
        Box {
            // Invisible, only to size the box to the widest mark.
            ProfileTexts.audienceMarks.forEach { Text(it.string(), Modifier.alpha(0f), style = style, maxLines = 1) }
            Text(audience, style = style, color = color, maxLines = 1)
        }
    }
}

private val AVATAR_SIZE = 80.dp

/** A count that opens nothing keeps the inset of the ones that do, so the three line up. */
private val AppHighlightInsetPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
