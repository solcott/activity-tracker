package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubPlace
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ClubSerializationTest {
    private val profile =
        ClubProfileRecord(
            sports = listOf(SegmentSportGroup.RIDE),
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            homeLocation = ClubPlace(lat = 405200000, lng = -1118600000, name = "Draper, Utah"),
            homeArea = ClubArea(405000000, minLng = -1119000000, maxLat = 405500000, maxLng = -1118000000),
            kind = ClubKind.ORGANIZATION,
        )

    @Test
    fun profileRoundTripsWithItsType() {
        val json = AtJson.encodeToJsonElement(ClubProfileRecord.serializer(), profile).jsonObject
        assertEquals(Nsid.CLUB_PROFILE, json["\$type"]?.jsonPrimitive?.content)
        assertFalse("cover" in json)
        assertEquals(profile, AtJson.decodeFromJsonElement(ClubProfileRecord.serializer(), json))
    }

    @Test
    fun membersShownIsOmittedUntilSet() {
        assertFalse("membersShown" in AtJson.encodeToJsonElement(ClubProfileRecord.serializer(), profile).jsonObject)
        val shown = profile.copy(membersShown = true)
        val json = AtJson.encodeToJsonElement(ClubProfileRecord.serializer(), shown).jsonObject
        assertEquals("true", json["membersShown"]?.jsonPrimitive?.content)
        assertEquals(shown, AtJson.decodeFromJsonElement(ClubProfileRecord.serializer(), json))
    }

    @Test
    fun missingOrUnknownKindReadsAsClub() {
        val json = """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],"createdAt":"2026-12-01T10:00:00Z","kind":"guild"}"""
        val read = AtJson.decodeFromString(ClubProfileRecord.serializer(), json)
        assertEquals("guild", read.kind)
        assertEquals(ClubKind.CLUB, ClubKind.of(read.kind))
        assertEquals(ClubKind.CLUB, ClubKind.of(null))
    }

    @Test
    fun clubViewRoundTrips() {
        val view =
            ClubView(
                basic =
                    ClubViewBasic(
                        did = Did("did:plc:club"),
                        handle = Handle("lonepeak.clubs.test"),
                        displayName = "Lone Peak Riders",
                        sports = listOf(SegmentSportGroup.RIDE),
                        kind = ClubKind.CLUB,
                        joinPolicy = JoinPolicy.APPROVAL,
                        visibility = ClubVisibility.PUBLIC,
                        memberCount = 12,
                        access = ClubAccess.FULL,
                        distance = 3200,
                        viewer = ClubViewerState(member = true, roles = listOf(ClubRole.OWNER, ClubRole.MEMBER)),
                    ),
                memberListVisibility = ClubMemberListVisibility.MEMBERS,
                rules = emptyList(),
                homeArea = profile.homeArea,
            )
        val text = AtJson.encodeToString(ClubView.serializer(), view)
        assertEquals(view, AtJson.decodeFromString(ClubView.serializer(), text))
        assertFalse("unconfirmed" in text, text)
    }

    @Test
    fun searchParamsOmitWhatIsntGiven() {
        val text = AtJson.encodeToString(SearchClubs.Params.serializer(), SearchClubs.Params(sports = listOf("ride")))
        assertEquals("""{"sports":["ride"]}""", text)
    }
}
