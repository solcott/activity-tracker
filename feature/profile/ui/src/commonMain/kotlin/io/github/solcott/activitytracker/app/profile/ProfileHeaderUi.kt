package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.SignedOutTexts
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.IdentityMarkBadges
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SignedOutCard
import io.github.solcott.activitytracker.app.ui.StatusBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppAddRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeaderGap
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.countryName
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The bio, each mention in it a link to its page (feed/mentions). */
@Composable
internal fun Bio(bio: MentionText, onEvent: (ProfileEvent) -> Unit) {
    LinkedText(bio, onOpen = { onEvent(ProfileEvent.OpenMention(it)) }, style = MaterialTheme.typography.bodyLarge)
}

/**
 * The profile's header: who the athlete is (avatar, name, handle and what's between you), the labels' notices, their bio and sports, the
 * counts, one row of actions, and the details this viewer may see in the About card; an organization's page draws [OrganizationHeader].
 */
@Composable
internal fun ProfileHeader(state: ProfileState, retry: () -> Unit, modifier: Modifier = Modifier) {
    val profile = state.profile ?: return
    // An organization's page has a header of its own (clubs/organization-accounts).
    state.organization?.let { org ->
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OrganizationHeader(state, org, retry)
            SignedOutProfileCard(state)
        }
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // The activities show their own refresh below; the header's shows here only when they don't.
        RefreshStatus(state.content, UiError.Kind.LoadProfile, retry, showProgress = state.blocking)
        state.error?.let { ErrorText(it) }
        Identity(state, profile)
        ModerationNotice(ModerationDecision.of(profile.labels, null, state.isSelf), state.isSelf)
        state.bio?.let { Bio(it, state.eventSink) }
        Sports(state.sports.toImmutableList(), onAdd = { state.eventSink(ProfileEvent.EditProfile) }.takeIf { state.offersAddSports })
        Counts(state.counts.toImmutableList(), state.eventSink)
        if (state.goals.showsAny) {
            ProfileGoalsCard(
                state.goals,
                onAll = { state.eventSink(ProfileEvent.OpenGoals) },
                onGoal = { state.eventSink(ProfileEvent.OpenGoal(it)) },
            )
        }
        if (state.showsClimbing) ProfileClimbingCard(state, onOpen = { state.eventSink(ProfileEvent.OpenClimbing) })
        ProfileActionsRow(state)
        About(state)
        SignedOutProfileCard(state)
    }
}

/**
 * The sign-in card closing the header of a profile shared with someone who isn't signed in (profile/signed-out-profile): the page's one
 * call to sign in, in the header pane when wide and above the tabs when narrow. Nothing for a signed-in viewer.
 */
@Composable
private fun SignedOutProfileCard(state: ProfileState) {
    val viewer = state.signedOut ?: return
    val reason = SignInReason.MoreFrom(viewer.authorName)
    WithWindowWidth { width ->
        SignedOutCard(
            title = SignedOutTexts.author(viewer.authorName),
            line = SignedOutTexts.profileLine(viewer.authorName),
            onSignIn = { state.eventSink(ProfileEvent.AskSignIn(reason)) },
            onCreateAccount = { state.eventSink(ProfileEvent.AskSignIn(reason, createAccount = true)) },
            compact = width == WindowWidth.Compact,
        )
    }
}

/**
 * An organization's latest trail updates (clubs/organization-accounts): each trail's name over what changed and when, with its status
 * badge, opening the trail: the Updates tab's card, which the tab names. One stop for a screen reader per row, its sentence.
 */
@Composable
internal fun OrganizationUpdates(state: ProfileState, modifier: Modifier = Modifier) {
    Column(modifier) {
        AppStripCard(state.organizationUpdates) { _, row ->
            val description = row.spoken.string()
            AppListRow(
                title = row.name,
                summary = row.line.string(),
                onClick = { state.eventSink(ProfileEvent.OpenTrail(row)) },
                placement = HighlightPlacement.Fill,
                modifier =
                    Modifier.clearAndSetSemantics {
                        contentDescription = description
                        onClick { state.eventSink(ProfileEvent.OpenTrail(row)).let { true } }
                    },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(row.statusMark)
                        PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )
        }
    }
}

/** The avatar beside the athlete's name over their handle, and the badges saying they follow you or approve followers. */
@Composable
private fun Identity(state: ProfileState, profile: ProfileView) {
    ProfileIdentityRow(state, profile) {
        val marks = state.identityMarks
        if (state.followsYou || state.approvesFollowers || marks.showsAny) {
            FlexBox(
                Modifier.padding(top = 6.dp),
                config = {
                    wrap(FlexWrap.Wrap)
                    gap(6.dp)
                },
            ) {
                IdentityMarkBadges(
                    marks,
                    LabelText.name(profile).string(),
                    onOpen = { did, isClub -> state.eventSink(ProfileEvent.OpenOrganization(did, isClub)) },
                    onEditProfile = { state.eventSink(ProfileEvent.EditProfile) },
                )
                if (state.followsYou) MarkBadge(ProfileTexts.followsYou.string())
                if (state.approvesFollowers) MarkBadge(ProfileTexts.approvesFollowers.string(), icon = AppIcon.Lock)
            }
        }
    }
}

/**
 * The avatar beside the name over the handle, with [content] under them: the identity an athlete's header and an organization's
 * ([OrganizationIdentity]) share.
 */
@Composable
internal fun ProfileIdentityRow(state: ProfileState, profile: ProfileView, content: @Composable ColumnScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(
            profile.avatar,
            LabelText.name(profile).string(),
            AVATAR_SIZE,
            blur = state.avatarBlur,
            onReveal = { state.revealed.eventSink(profile.did.value) },
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SelectableText {
                Text(
                    ProfileTexts.title(profile).string(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            // The handle repeats the name when there's no display name; it then says nothing new.
            LabelText.handleLine(profile.handle.value)
                ?.takeIf { profile.displayName != null }
                ?.let {
                    SelectableText {
                        Text(
                            it.string(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            content()
        }
    }
}

/**
 * The sports the athlete lists, each its icon and name in a hairline pill. With none, the owner sees edit profile's Add pill ([onAdd],
 * which opens Edit profile) and anyone else nothing (DESIGN.md "Read and edit").
 */
@Composable
private fun Sports(sports: ImmutableList<ProfileSport>, onAdd: (() -> Unit)?) {
    if (sports.isEmpty()) {
        onAdd?.let { add ->
            SportPill(
                ProfileTexts.addSports.string(),
                { PlatformIcon(AppIcon.Add, null, it, tint = MaterialTheme.colorScheme.primary, size = 18.dp) },
                onClick = add,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        return
    }
    FlexBox(
        config = {
            wrap(FlexWrap.Wrap)
            gap(8.dp)
        },
    ) {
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
internal fun Counts(counts: ImmutableList<ProfileCount>, eventSink: (ProfileEvent) -> Unit) {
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
    Column {
        AppSectionHeader(ProfileTexts.about.string(), gap = AppSectionHeaderGap)
        AppStripCard {
            AppStripRows(rows) { _, fact ->
                FactRow(fact)
            }
            if (state.offersAddDetails) {
                AppStripDivider()
                // The owner's Add details at the end of an About card with nothing but when they joined: opens Edit profile.
                AppAddRow(ProfileTexts.addDetails.string(), onClick = { state.eventSink(ProfileEvent.EditProfile) })
            }
        }
        if (rows.any { it.audience != null }) {
            AppSectionFooter(ProfileTexts.aboutOwnNote.string(), Modifier.padding(top = 8.dp))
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
            // Two lines at most, as edit profile's strip summaries (DESIGN.md "Read and edit").
            Text(
                fact.value.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        fact.audience?.let { AudienceMark(it.string(), fact.audienceDescription?.string(), fact.audienceIcon) }
    }
}

private val AVATAR_SIZE = 80.dp

/** A count that opens nothing keeps the inset of the ones that do, so the three line up. */
private val AppHighlightInsetPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
