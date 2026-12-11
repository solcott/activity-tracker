package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.handleLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import kotlinx.collections.immutable.toImmutableList

/**
 * An organization's page header (clubs/organization-accounts; .impeccable/surfaces/activitytracker-app-profile-organizationpage.md): its
 * name and handle beside the avatar, its kind with its verified domain, its grant line, the club it posts through as a row opening the
 * club, what it's about and its contact (a link when it's an email address or web address), the follower counts, and Follow or the owner's
 * entries; on its own page, the notice while its club hasn't named it back. No sports, activity count, goals or athlete details.
 */
@Composable
internal fun OrganizationHeader(state: ProfileState, org: ProfileOrganization, retry: () -> Unit, modifier: Modifier = Modifier) {
    val profile = state.profile ?: return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RefreshStatus(state.content, UiError.Kind.LoadProfile, retry, showProgress = state.blocking)
        state.error?.let { ErrorText(it) }
        OrganizationIdentity(state, profile, org)
        ModerationNotice(ModerationDecision.of(profile.labels, null, state.isSelf), state.isSelf)
        state.organizationWaiting?.let { waiting ->
            AppBanner(
                AppBannerTone.Info,
                action = {
                    AppTextButton(onClick = { state.eventSink(ProfileEvent.OpenOrganizationSettings) }) {
                        Text(OrganizationTexts.openSettings.string())
                    }
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(waiting.string())
                    Text(
                        OrganizationTexts.clubWaitingHelp.string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        ClubThrough(org, onOpen = { state.eventSink(ProfileEvent.OpenClub(it)) })
        (org.about ?: state.bio)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        org.contact?.let { Contact(it, org.contactLink) }
        Counts(state.counts.toImmutableList(), state.eventSink)
        ProfileActionsRow(state)
    }
}

/** The avatar beside the name over the handle, then the kind and verified domain as badges, then the grant line. */
@Composable
private fun OrganizationIdentity(state: ProfileState, profile: ProfileView, org: ProfileOrganization) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(
            profile.avatar,
            profile.shownName,
            AVATAR_SIZE,
            blur = state.avatarBlur,
            onReveal = { state.revealed.eventSink(profile.did.value) },
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(ProfileTexts.title(profile).string(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (profile.displayName != null) {
                Text(
                    handleLabel(profile.handle.value),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlexBox(
                Modifier.padding(top = 6.dp),
                config = {
                    wrap(FlexWrap.Wrap)
                    gap(6.dp)
                },
            ) {
                MarkBadge(org.kind.string())
                org.domain?.let { DomainBadge(it, organizationClass = org.organizationClass) }
                if (state.followsYou) MarkBadge(ProfileTexts.followsYou.string())
            }
            org.grant?.let {
                Text(
                    it.string(),
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The club that posts the organization's trail updates, its avatar beside the line saying so, opening the club; nothing with none linked.
 */
@Composable
private fun ClubThrough(org: ProfileOrganization, onOpen: (String) -> Unit) {
    val club = org.club ?: return
    val line = org.clubLine ?: return
    AppStripCard {
        AppItemRow(
            title = { Text(line.string(), style = MaterialTheme.typography.bodyLarge) },
            onClick = { onOpen(club) },
            leading = { Avatar(org.clubAvatar, org.clubName.orEmpty(), CLUB_AVATAR_SIZE) },
            trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
    }
}

/** The contact as written, opening [link] (its `mailto:` or web address) when there is one. */
@Composable
private fun Contact(contact: String, link: String?) {
    if (link == null) {
        Text(contact, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val linkColor = MaterialTheme.colorScheme.primary
    Text(
        buildAnnotatedString {
            withLink(LinkAnnotation.Url(link, TextLinkStyles(SpanStyle(color = linkColor)))) { append(contact) }
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** An organization's latest trail updates, or that it has none yet; none while the viewer blocks it. */
internal fun LazyListScope.updatesSection(state: ProfileState) {
    if (state.blocking) return
    if (state.organizationUpdates.isNotEmpty()) item(key = UPDATES_KEY) { OrganizationUpdates(state) }
    if (state.organizationUpdatesEmpty) {
        item(key = NO_UPDATES_KEY) {
            Text(
                OrganizationTexts.updatesEmpty.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val AVATAR_SIZE = 80.dp
private val CLUB_AVATAR_SIZE = 36.dp
private const val UPDATES_KEY = "updates"
private const val NO_UPDATES_KEY = "noUpdates"
