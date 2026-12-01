package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlinx.collections.immutable.persistentListOf

// Clubs (clubs/club-page): Lone Peak Riders, which Alice runs, and two clubs she's in.

/** A club row as the AppView serves it. */
@Suppress("LongParameterList")
fun fakeClub(
    did: String = "did:plc:lonepeak",
    name: String = "Lone Peak Riders",
    sports: List<String> = listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN),
    place: String? = "Draper, Utah",
    members: Int = 37,
    joinPolicy: String = JoinPolicy.APPROVAL,
    visibility: String = ClubVisibility.PUBLIC,
    access: String = ClubAccess.FULL,
    roles: List<String>? = listOf(ClubRole.OWNER, ClubRole.MEMBER),
): ClubViewBasic =
    ClubViewBasic(
        did = Did(did),
        handle = Handle("${did.substringAfterLast(':')}.clubs.example.com"),
        displayName = name,
        sports = sports,
        kind = ClubKind.CLUB,
        joinPolicy = joinPolicy,
        visibility = visibility,
        memberCount = members,
        access = access,
        homeLocation = place?.let { ClubPlace(405_200_000, -1_118_600_000, it) },
        viewer = roles?.let { ClubViewerState(member = true, roles = it) },
    )

/** A club's page. */
fun fakeClubView(basic: ClubViewBasic = fakeClub(), rules: Boolean = true): ClubView =
    ClubView(
        basic = basic,
        memberListVisibility = ClubMemberListVisibility.MEMBERS,
        rules =
            if (rules) {
                listOf(
                    ClubRuleView("at:space/${basic.did.value}/org.atgrp.members/self/r1", "No drop", "We regroup at every junction."),
                    ClubRuleView("at:space/${basic.did.value}/org.atgrp.members/self/r2", "Lights after dusk", "Front and rear."),
                )
            } else {
                emptyList()
            },
        description = "Dawn rides on the Corner Canyon trails, Tuesdays and Saturdays. All paces welcome.",
    )

object ClubsHomeSamples {
    private val content =
        ClubsHomeContent(
            persistentListOf(
                fakeClub(),
                fakeClub("did:plc:dirt", "Draper Dirt", listOf(SegmentSportGroup.RIDE), members = 12, roles = listOf(ClubRole.MEMBER)),
                fakeClub(
                    "did:plc:nordic",
                    "Wasatch Nordic",
                    listOf(SegmentSportGroup.NORDIC),
                    place = "Park City, Utah",
                    members = 1,
                    visibility = ClubVisibility.PRIVATE,
                    roles = listOf(ClubRole.ADMIN, ClubRole.MEMBER),
                ),
            ),
        )

    val all: Map<String, ClubsHomeState>
        get() =
            mapOf(
                SampleKind.LOADING to ClubsHomeState(ContentStates.loading(ClubsHomeContent())),
                SampleKind.FAILED to ClubsHomeState(ContentStates.failed(ClubsHomeContent())),
                SampleKind.EMPTY to ClubsHomeState(ContentStates.loaded(ClubsHomeContent())),
                SampleKind.LOADED to ClubsHomeState(ContentStates.loaded(content)),
                SampleKind.REFRESHING to ClubsHomeState(ContentStates.refreshing(content)),
                SampleKind.REFRESH_FAILED to ClubsHomeState(ContentStates.refreshFailed(content)),
            )
}

object ClubSamples {
    private const val CLUB = "did:plc:lonepeak"
    private val club = fakeClubView()

    val all: Map<String, ClubState>
        get() =
            mapOf(
                SampleKind.LOADING to ClubState(CLUB, ContentStates.loading(null)),
                SampleKind.FAILED to ClubState(CLUB, ContentStates.failed(null)),
                SampleKind.LOADED to ClubState(CLUB, ContentStates.loaded(club)),
                SampleKind.REFRESHING to ClubState(CLUB, ContentStates.refreshing(club)),
                SampleKind.REFRESH_FAILED to ClubState(CLUB, ContentStates.refreshFailed(club)),
            )

    /** What [all]'s content-loading states don't show: a club whose members aren't shared, and a private one the viewer isn't in. */
    val variants: Map<String, ClubState>
        get() =
            mapOf(
                "limited" to
                    ClubState(CLUB, ContentStates.loaded(fakeClubView(fakeClub(access = ClubAccess.LIMITED, roles = null), rules = false))),
                "private" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(
                                fakeClub(
                                    name = "lonepeak.clubs.example.com",
                                    sports = emptyList(),
                                    place = null,
                                    members = 0,
                                    visibility = ClubVisibility.PRIVATE,
                                    access = ClubAccess.UNAVAILABLE,
                                    roles = null,
                                ),
                                rules = false,
                            ),
                        ),
                    ),
            )
}
