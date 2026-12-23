package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy

/** What club screens say, chosen here for the shared and the native UI (dev/shared-display-text). */
object ClubTexts {
    /** The notice over a club page this device can't act on yet: that it isn't signed in as the club, then what signing in lets it do. */
    val signInNeeded: AppText = AppText.named("club_sign_in_needed")
    val signInNeededLine: AppText = AppText.named("club_sign_in_needed_line")

    /**
     * A club owner's page without a session as the club on this device (design D6): Sign in as the club, or that it waits for the browser
     * while [signingIn]. Manage club, Invite people, the club's own forms and New club goal (goals/club-goals) show it.
     */
    fun signIn(signingIn: Boolean): AppText = AppText.named(if (signingIn) "club_signing_in" else "club_sign_in_as")

    /** The club's sports, joined ("Ride and Run"), or null for a club with none. */
    fun sports(club: ClubViewBasic): AppText? =
        AppText.joined(club.sports.map { AppText.Named("segment_sport_$it", fallback = AppText.written(it)) })

    /** "37 members". */
    fun members(club: ClubViewBasic): AppText = AppText.count("club_members", club.memberCount)

    /** Where the club is based, as it names it, or null. */
    fun place(club: ClubViewBasic): AppText? = club.homeLocation?.name?.takeIf { it.isNotBlank() }?.let(AppText::written)

    /** The sports and the place on one line ("Ride · Draper, Utah"), or null with neither. */
    fun summary(club: ClubViewBasic): AppText? = listOfNotNull(sports(club), place(club)).let(AppText::dotted)

    /** The viewer's role label, the highest they hold that's shown (Owner, Admin, Moderator), or null for a member. */
    fun role(club: ClubViewBasic): AppText? = role(club.viewer?.roles.orEmpty())

    /** The label for the highest of [roles] that's shown (Owner, Admin, Moderator), or null for a member. */
    fun role(roles: List<String>): AppText? {
        val shown = listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR).firstOrNull { it in roles }
        return shown?.let { AppText.named("club_role_$it") }
    }

    /** How to join: "Anyone can join", "Approve requests" or "Invite only" (an unknown policy reads as invite only). */
    fun joinPolicy(club: ClubViewBasic): AppText =
        AppText.named(
            when (club.joinPolicy) {
                JoinPolicy.OPEN -> "club_join_open"
                JoinPolicy.APPROVAL -> "club_join_approval"
                else -> "club_join_invite"
            },
        )

    /** The visibility badge for a club that isn't public, or null. */
    fun visibility(club: ClubViewBasic): AppText? =
        when (club.visibility) {
            ClubVisibility.UNLISTED -> AppText.named("club_visibility_unlisted")
            ClubVisibility.PRIVATE -> AppText.named("club_visibility_private")
            else -> null
        }

    /** A club the AppView reads only in part: its members aren't shared, or nothing is (design D4). */
    fun accessNote(club: ClubViewBasic): AppText? =
        when (club.access) {
            ClubAccess.FULL -> null
            ClubAccess.LIMITED -> AppText.named("club_access_limited")
            else -> AppText.named("club_access_unavailable")
        }
}
