package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** What a club invite says in the Inbox (dev/shared-display-text). */
object ClubInvitesTexts {
    /** "Expires 9 Dec", in [zone]; null for an invite that doesn't lapse. */
    fun expiry(invite: ClubInvite, zone: TimeZone): AppText? =
        invite.expiresAt?.let { AppText.named("club_invite_expires", DateText.of(it.toLocalDateTime(zone).date)) }

    /** The club's message, or null for none. */
    fun message(invite: ClubInvite): AppText? = invite.message?.takeIf { it.isNotBlank() }?.let(AppText::written)
}
