package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlinx.collections.immutable.persistentListOf

/** Which list a club row is in, which sets what its muted line and badge say (design D2 of redesign-clubs-home). */
enum class ClubRowKind {
    /** One of the athlete's clubs: its place and member count, and their role. */
    Member,

    /** A club the athlete asked to join: "Waiting for approval", marked Pending. */
    Requested,

    /** A search result or a club near them: its sports, distance, member count and how to join; no badge. */
    Result,

    /** A club inviting the athlete, or one that approved their request: its sports and member count; no badge. */
    Invite,
}

/**
 * What a club row says in each list (DESIGN.md "Club row", redesign-clubs-home design D2), chosen here for the shared and the native
 * `ClubRow` (dev/shared-display-text).
 */
object ClubRowTexts {
    /**
     * A club row's one muted line (design D2): for [ClubRowKind.Member] the place and member count ("Draper, Utah · 37 members"); for
     * [ClubRowKind.Requested] "Waiting for approval"; for [ClubRowKind.Result] the sports, the distance when the list is [ranked] by it (in
     * [units]), the member count, then "Ask to join" or "Invite only" when it isn't open; for [ClubRowKind.Invite] the sports and member
     * count.
     */
    fun rowLine(club: ClubViewBasic, kind: ClubRowKind, units: UnitSystem, ranked: Boolean): AppText =
        when (kind) {
            ClubRowKind.Member -> rowParts(listOfNotNull(ClubTexts.place(club), ClubTexts.members(club))) ?: ClubTexts.members(club)
            ClubRowKind.Requested -> AppText.named("club_waiting_approval")
            ClubRowKind.Invite -> sportsAndMembers(club)
            ClubRowKind.Result -> {
                val distance = club.distance?.takeIf { ranked }?.let { PeopleTexts.distance(it.toLong(), units) }
                rowParts(listOfNotNull(ClubTexts.sports(club), distance, ClubTexts.members(club), joinNote(club)))
                    ?: ClubTexts.members(club)
            }
        }

    /** The sports and member count on one line ("Run · 54 members"): an invite's line. */
    fun sportsAndMembers(club: ClubViewBasic): AppText =
        rowParts(listOfNotNull(ClubTexts.sports(club), ClubTexts.members(club))) ?: ClubTexts.members(club)

    /** A club row's trailing badge (design D2): the role for a member's club, Pending for a request, none otherwise. */
    fun rowBadge(club: ClubViewBasic, kind: ClubRowKind): AppText? =
        when (kind) {
            ClubRowKind.Member -> ClubTexts.role(club)
            ClubRowKind.Requested -> AppText.named("club_pending")
            ClubRowKind.Result,
            ClubRowKind.Invite -> null
        }

    /** The badge's kind: a request's Pending is a state (a status badge); a role is a plain badge, so this is null for it. */
    fun rowStatus(club: ClubViewBasic, kind: ClubRowKind): StatusMark? =
        rowBadge(club, kind)?.takeIf { kind == ClubRowKind.Requested }?.let { StatusMark(it, StatusKind.Pending) }

    /** What a club row reads as, one element (design D9): its name, its badge, then its line. */
    fun rowLabel(club: ClubViewBasic, kind: ClubRowKind, units: UnitSystem, ranked: Boolean): AppText =
        AppText.joined(listOfNotNull(AppText.written(club.displayName), rowBadge(club, kind), rowLine(club, kind, units, ranked)))
            ?: AppText.written(club.displayName)

    /** "Ask to join" for an approval club, "Invite only" for an invite club (or a policy the app doesn't know), none for an open one. */
    private fun joinNote(club: ClubViewBasic): AppText? =
        when (club.joinPolicy) {
            JoinPolicy.OPEN -> null
            JoinPolicy.APPROVAL -> AppText.named("club_join_ask")
            else -> AppText.named("club_join_invite")
        }

    /**
     * Which of [AVATAR_TONES] quiet tones a club's initial sits on when it has no avatar, picked from its DID so a club keeps its tone
     * everywhere and on every platform.
     */
    fun avatarTone(club: ClubViewBasic): Int = avatarToneOf(club.did.value)

    /** [avatarTone] for the club whose DID is [did], where only that is at hand (a trail's steward line). */
    fun avatarToneOf(did: String): Int = did.fold(0) { hash, c -> hash * HASH_STEP + c.code }.mod(AVATAR_TONES)

    /**
     * The colour of the tone [avatarTone] picks for [club], light or [dark], as 0xRRGGBB, for both UIs: quiet tones low in chroma so none
     * reads as violet (kept for actions) or amber (likes): sage, sand, slate and clay.
     */
    fun avatarRgb(club: ClubViewBasic, dark: Boolean): Int = avatarRgbOf(club.did.value, dark)

    /** [avatarRgb] for the club whose DID is [did]. */
    fun avatarRgbOf(did: String, dark: Boolean): Int = AVATAR_RGB[avatarToneOf(did) * 2 + if (dark) 1 else 0]

    /**
     * A row's line parts joined by " · " as a person row's are (`people_dot_pair`: the dot kept on its part's line), so a wrapped line
     * never starts with the dot; null for none.
     */
    private fun rowParts(parts: List<AppText>): AppText? = parts.reduceOrNull { line, next -> AppText.named("people_dot_pair", line, next) }

    /** How many quiet tones a club's initial may sit on. */
    const val AVATAR_TONES = 4

    /** [AVATAR_TONES] tones as 0xRRGGBB, each light then dark. */
    private val AVATAR_RGB =
        persistentListOf(
            0xDDE6DA,
            0x33402F, // sage
            0xEDE3D2,
            0x473D2C, // sand
            0xDCE2EA,
            0x2E3846, // slate
            0xEBDCD6,
            0x46332C, // clay
        )

    private const val HASH_STEP = 31
}
