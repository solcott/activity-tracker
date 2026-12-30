package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a club row's muted line and badge say in each list (redesign-clubs-home, design D2). */
class ClubRowTextsTest {
    private fun club(
        joinPolicy: String = JoinPolicy.OPEN,
        place: String? = "Draper, Utah",
        distance: Int? = null,
        roles: List<String>? = listOf(ClubRole.OWNER, ClubRole.MEMBER),
    ) =
        ClubViewBasic(
            did = Did("did:plc:lonepeak"),
            handle = Handle("lonepeak.clubs.example.com"),
            displayName = "Lone Peak Riders",
            sports = listOf("run"),
            kind = ClubKind.CLUB,
            joinPolicy = joinPolicy,
            visibility = ClubVisibility.PUBLIC,
            memberCount = 37,
            access = ClubAccess.FULL,
            homeLocation = place?.let { ClubPlace(405_000_000, lng = -1_118_000_000, name = it) },
            distance = distance,
            viewer = roles?.let { ClubViewerState(member = true, roles = it) },
        )

    private val run = AppText.Named("segment_sport_run", fallback = AppText.written("run"))
    private val members = AppText.count("club_members", 37)

    /** A row's parts as it joins them: the person row's " · ", the dot kept on its part's line. */
    private fun parts(first: AppText, vararg next: AppText): AppText =
        next.fold(first) { line, text -> AppText.named("people_dot_pair", line, text) }

    private fun line(club: ClubViewBasic, kind: ClubRowKind, ranked: Boolean = false) =
        ClubRowTexts.rowLine(club, kind, UnitSystem.Metric, ranked)

    @Test
    fun aMembersClubSaysWhereItIsAndHowManyAndBadgesTheRole() {
        assertEquals(parts(AppText.written("Draper, Utah"), members), line(club(), ClubRowKind.Member))
        assertEquals(AppText.named("club_role_owner"), ClubRowTexts.rowBadge(club(), ClubRowKind.Member))
        assertEquals(members, line(club(place = null), ClubRowKind.Member))
        assertNull(ClubRowTexts.rowBadge(club(roles = listOf(ClubRole.MEMBER)), ClubRowKind.Member), "no badge for a plain member")
    }

    @Test
    fun aRequestWaitsForApprovalMarkedPending() {
        assertEquals(AppText.named("club_waiting_approval"), line(club(roles = null), ClubRowKind.Requested))
        assertEquals(AppText.named("club_pending"), ClubRowTexts.rowBadge(club(roles = null), ClubRowKind.Requested))
    }

    @Test
    fun pendingIsAStatusAndARoleIsNot() {
        assertEquals(
            StatusMark(AppText.named("club_pending"), StatusKind.Pending),
            ClubRowTexts.rowStatus(club(roles = null), ClubRowKind.Requested),
        )
        assertNull(ClubRowTexts.rowStatus(club(), ClubRowKind.Member), "Owner stays a plain role badge")
    }

    @Test
    fun aResultSaysItsSportsAndMembersAndHowToJoinWhenNotOpen() {
        assertEquals(parts(run, members), line(club(), ClubRowKind.Result))
        assertEquals(parts(run, members, AppText.named("club_join_ask")), line(club(JoinPolicy.APPROVAL), ClubRowKind.Result))
        assertEquals(parts(run, members, AppText.named("club_join_invite")), line(club(JoinPolicy.INVITE), ClubRowKind.Result))
        assertEquals(parts(run, members, AppText.named("club_join_invite")), line(club("unknown"), ClubRowKind.Result))
        assertNull(ClubRowTexts.rowBadge(club(), ClubRowKind.Result))
    }

    @Test
    fun aResultSaysHowFarOnlyWhenRankedByDistance() {
        val near = club(distance = 18_000)
        // Brief, as a person row's: whole kilometres from 10 up, one decimal below.
        val distance = AppText.named("people_distance_km", AppText.written("18"))
        assertEquals(parts(run, distance, members), line(near, ClubRowKind.Result, ranked = true))
        assertEquals(parts(run, members), line(near, ClubRowKind.Result, ranked = false))
        val close = AppText.named("people_distance_km", AppText.written("3.2"))
        assertEquals(parts(run, close, members), line(club(distance = 3_200), ClubRowKind.Result, ranked = true))
    }

    @Test
    fun anInviteSaysItsSportsAndMembers() {
        assertEquals(parts(run, members), line(club(), ClubRowKind.Invite))
        assertNull(ClubRowTexts.rowBadge(club(), ClubRowKind.Invite))
    }

    @Test
    fun theRowReadsAsItsNameBadgeAndLine() {
        val label = ClubRowTexts.rowLabel(club(), ClubRowKind.Member, UnitSystem.Metric, false)
        assertEquals(
            AppText.joined(listOf(AppText.written("Lone Peak Riders"), AppText.named("club_role_owner"), line(club(), ClubRowKind.Member))),
            label,
        )
    }

    @Test
    fun aClubKeepsItsAvatarTone() {
        val tone = ClubRowTexts.avatarTone(club())
        assertTrue(tone in 0 until ClubRowTexts.AVATAR_TONES)
        assertEquals(tone, ClubRowTexts.avatarTone(club(roles = null)))
    }

    /** White, muted white (80%) and a white button's label, which is the ground itself, on every club's ground (clubs/club-page). */
    @Test
    fun aClubHeadersWordsReadOnEveryGround() {
        assertEquals(ClubRowTexts.AVATAR_TONES, palettes(dark = false).size)
        (palettes(dark = false) + palettes(dark = true)).forEach { (_, palette) ->
            assertTrue(contrast(WHITE, palette.ground) >= 4.5, "white on ${palette.ground.toString(16)}")
            assertTrue(contrast(mutedOn(palette.ground), palette.ground) >= 4.5, "muted on ${palette.ground.toString(16)}")
        }
    }

    @Test
    fun aClubKeepsItsGroundInDarkAndItsRangesStopAStepEarlier() {
        val dark = palettes(dark = true)
        palettes(dark = false).forEach { (tone, light) ->
            val night = dark.getValue(tone)
            assertEquals(light.ground, night.ground)
            assertEquals(light.middleRange, night.frontRange)
            assertEquals(light.farRange, night.middleRange)
            listOf(light, night).forEach { palette ->
                val steps = listOf(palette.ground, palette.farRange, palette.middleRange, palette.frontRange).map(::luminance)
                assertEquals(steps.sorted(), steps, "lighter toward the front")
            }
        }
    }

    /** Each tone's palette, by its tone. */
    private fun palettes(dark: Boolean): Map<Int, ClubHeaderPalette> =
        (0 until 40).map { "did:plc:club$it" }.associate { ClubRowTexts.avatarToneOf(it) to ClubHeaderLook.paletteOf(it, dark) }

    private fun mutedOn(ground: Int): Int =
        listOf(16, 8, 0).fold(0) { rgb, shift -> rgb or ((0.8 * 255 + 0.2 * ((ground shr shift) and 0xFF)).toInt() shl shift) }

    private fun contrast(one: Int, other: Int): Double {
        val (dark, light) = listOf(luminance(one), luminance(other)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(rgb: Int): Double {
        val (r, g, b) =
            listOf(16, 8, 0).map { shift ->
                val c = ((rgb shr shift) and 0xFF) / 255.0
                if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
            }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private companion object {
        const val WHITE = 0xFFFFFF
    }
}
