package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.SegmentViews
import io.github.solcott.activitytracker.appview.api.TrailStewardViews
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.storeClubHandle
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.segments.isLiveTrailUpdatePhoto
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.BeforeTest
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject

/**
 * Trail stewards' fixtures (clubs/trail-stewards, clubs/organization-accounts): Draper's organization club, applications, decisions and
 * updates.
 */
open class StewardTestBase : TrailReportTestBase() {
    protected val draper = "did:plc:draper"
    protected val operator = "did:plc:operator"
    protected val domains = ClubDomains(setOf(".clubs.test"))
    protected val stewards = TrailStewardViews(db, ClubImageUrls("https://appview.test"), domains, clock)
    protected val decisions = StewardshipDecisions(db, domains, clock)
    protected val views =
        SegmentViews(
            db,
            AvatarUrls("https://appview.test"),
            clock,
            segmentImporter = Did(importer),
            media = MediaUrls("https://appview.test"),
            stewards = stewards,
        )
    protected val other = segmentUri("3kz", importer)

    @BeforeTest
    fun setUp() {
        activeSegment()
        activeSegment("3kz")
        organization(draper, "Draper Trail Alliance", handle = "drapertrails.org", members = mapOf(alice to listOf(ClubRole.ADMIN)))
    }

    protected fun now() = clock.now.toEpochMilliseconds()

    protected fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    protected fun clubSpace(club: String, type: String) = SpaceUri.of(Did(club), type, "self")

    /** An organization club with [handle] and [members] (DID to roles), all confirmed, readable in full by the AppView. */
    @Suppress("LongParameterList") // One knob per way a fixture club differs.
    protected fun organization(
        did: String,
        name: String,
        handle: String,
        members: Map<String, List<String>> = emptyMap(),
        kind: String = "organization",
        org: String? = null,
    ) = runBlocking {
        db.tx {
            val club = Did(did)
            val meta = clubSpace(did, Nsid.ATGRP_META)
            val membersSpace = clubSpace(did, Nsid.ATGRP_MEMBERS)
            upsertClubRecord(meta, Nsid.ATGRP_ABOUT, "self", json("""{"${'$'}type":"org.atgrp.about","displayName":"$name"}"""), now())
            upsertClubRecord(
                meta,
                POLICY,
                "self",
                json("""{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":true}}"""),
                now(),
            )
            upsertClubRecord(
                clubSpace(did, Nsid.SPACE_CLUB),
                Nsid.CLUB_PROFILE,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],"kind":"$kind",""" +
                        """${org?.let { """"org":"$it",""" }.orEmpty()}"createdAt":"2026-10-14T07:00:00Z"}""",
                ),
                now(),
            )
            storeClubHandle(club, handle, now() + 1.days.inWholeMilliseconds)
            members.forEach { (member, roles) ->
                upsertClubRecord(
                    membersSpace,
                    Nsid.ATGRP_MEMBERSHIP,
                    member,
                    json(
                        """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z"}""",
                    ),
                    now(),
                )
                setConfirmation(club, Did(member), "3m1", present = true, now = now())
            }
            updateClubAccess(club, membersSpace, synced = true, now = now())
        }
    }

    /** [club]'s application for [subjects], or for [area], with [extra] fields (`,"role":"landManager"`). */
    protected fun apply(
        club: String = draper,
        subjects: List<String> = listOf(seg),
        area: StewardBox? = null,
        extra: String = "",
    ) = runBlocking {
        val areaJson = area?.let { ""","area":{"minLat":${it.minLat},"minLng":${it.minLng},"maxLat":${it.maxLat},"maxLng":${it.maxLng}}""" }
        db.tx {
            upsertClubRecord(
                clubSpace(club, Nsid.SPACE_CLUB),
                Nsid.CLUB_STEWARDSHIP_APPLICATION,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_STEWARDSHIP_APPLICATION}","subjects":[${subjects.joinToString { "\"$it\"" }}]""" +
                        """${areaJson.orEmpty()},"about":"We build trails","relationship":"Draper City partner",""" +
                        """"contact":"info@drapertrails.org"$extra,""" +
                        """"createdAt":"2026-11-01T00:00:00Z"}""",
                ),
                now(),
            )
        }
    }

    protected fun approve(club: String = draper, subjects: List<String>? = null, area: StewardBox? = null) = runBlocking {
        assertEquals(StewardshipDecision.Done, decisions.approve(club, subjects, area, operator))
    }

    /** [club]'s trail update [rkey] on [subjects], posted now. */
    @Suppress("LongParameterList")
    protected fun update(
        rkey: String,
        subjects: List<String> = listOf(seg),
        status: String? = null,
        notice: String? = null,
        conditions: List<String> = emptyList(),
        expires: kotlin.time.Duration = 30.days,
        club: String = draper,
        reopens: kotlin.time.Instant? = null,
        photos: List<String> = emptyList(),
    ) = runBlocking {
        val fields =
            listOfNotNull(
                status?.let { """"status":"$it"""" },
                reopens?.let { """"reopensAt":"$it"""" },
                notice?.let { """"notice":"$it"""" },
                """"conditions":[${conditions.joinToString { "\"$it\"" }}]""",
                """"subjects":[${subjects.joinToString { "\"$it\"" }}]""",
                """"images":[${photos.joinToString { photoJson(it) }}]""",
                """"expiresAt":"${clock.now + expires}"""",
                """"createdAt":"${clock.now}"""",
            )
        db.tx {
            upsertClubRecord(
                clubSpace(club, Nsid.SPACE_CLUB_TRAILS),
                Nsid.CLUB_TRAIL_UPDATE,
                rkey,
                json("""{"${'$'}type":"${Nsid.CLUB_TRAIL_UPDATE}",${fields.joinToString(",")}}"""),
                now(),
            )
        }
    }

    protected fun photoJson(cid: String) =
        """{"image":{"${'$'}type":"blob","ref":{"${'$'}link":"$cid"},"mimeType":"image/jpeg","size":1000},"alt":"Photo"}"""

    protected fun servesPhoto(cid: String, club: String = draper) = runBlocking { db.tx { isLiveTrailUpdatePhoto(club, cid, now()) } }

    protected fun segmentView(uri: String = seg, viewer: String? = null) = runBlocking {
        views.segment(viewer?.let(::Did), GetSegment.Params(AtUri(uri))).segment
    }

    protected companion object {
        const val POLICY = "com.atproto.space.policy"
    }
}
