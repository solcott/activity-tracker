package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.IdentityMarkBadges
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ProfileView

/** The You tab's photo on its sky's edge (ui/phone-sky), over the start of the name under it, ringed in the page's own colour. */
@Composable
internal fun ProfileMark(state: ProfileState, profile: ProfileView) {
    Box(Modifier.readableWidth().fillMaxWidth().padding(horizontal = 16.dp - MARK_RING)) {
        Box(Modifier.background(MaterialTheme.colorScheme.background, CircleShape).padding(MARK_RING)) { ProfilePhoto(state, profile) }
    }
}

@Composable
private fun ProfilePhoto(state: ProfileState, profile: ProfileView) {
    Avatar(
        profile.avatar,
        LabelText.name(profile).string(),
        AVATAR_SIZE,
        blur = state.avatarBlur,
        onReveal = { state.revealed.eventSink(profile.did.value) },
    )
}

/**
 * The avatar beside the name over the handle, with [content] under them: the identity an athlete's header and an organization's
 * ([OrganizationIdentity]) share.
 */
@Composable
internal fun ProfileIdentityRow(
    state: ProfileState,
    profile: ProfileView,
    photoInSky: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!photoInSky) ProfilePhoto(state, profile)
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
 * The badges under a profile's name, wrapping: its verifications and whether it follows the viewer, between the header's own [before] and
 * [after] them.
 */
@Composable
internal fun ProfileIdentityBadges(
    state: ProfileState,
    profile: ProfileView,
    before: @Composable () -> Unit = {},
    after: @Composable () -> Unit = {},
) {
    FlexBox(
        Modifier.padding(top = 6.dp),
        config = {
            wrap(FlexWrap.Wrap)
            gap(6.dp)
        },
    ) {
        before()
        IdentityMarkBadges(
            state.identityMarks,
            LabelText.name(profile).string(),
            onOpen = { did, isClub -> state.eventSink(ProfileEvent.OpenOrganization(did, isClub)) },
            onEditProfile = { state.eventSink(ProfileEvent.EditProfile) },
        )
        if (state.followsYou) MarkBadge(ProfileTexts.followsYou.string())
        after()
    }
}

private val AVATAR_SIZE = 80.dp
private val MARK_RING = 4.dp
