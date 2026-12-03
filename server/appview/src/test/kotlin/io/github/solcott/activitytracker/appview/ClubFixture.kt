package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.index.ensureClub
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import kotlin.test.AfterTest
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Clubs seeded as their spaces would be, their members' activities and choices, and queries as a viewer: shared by the club tests. */
abstract class ClubFixture : SpaceSyncFixture() {
    protected val now = clock.now.toEpochMilliseconds()

    /** Seeds a club as its spaces would: about, config, policies, profile, and memberships with confirmations for [confirmed]. */
    @Suppress("LongParameterList")
    protected fun club(
        did: String,
        name: String,
        joinPolicy: String = JoinPolicy.APPROVAL,
        metaPublic: Boolean = true,
        membersPublic: Boolean = false,
        unlisted: Boolean = false,
        sports: List<String> = listOf("ride"),
        home: Pair<Int, Int>? = null,
        memberships: Map<String, List<String>> = emptyMap(),
        confirmed: Set<String> = memberships.keys,
        withProfile: Boolean = true,
        membersSynced: Boolean = true,
    ) =
        transaction(db) {
            val club = Did(did)
            val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
            val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
            val clubSpace = SpaceUri.of(club, Nsid.SPACE_CLUB, "self")
            ensureClub(club, now, "${did.substringAfterLast(':')}.clubs.test")
            upsertClubRecord(meta, Nsid.ATGRP_ABOUT, "self", json("""{"${'$'}type":"org.atgrp.about","displayName":"$name"}"""), now)
            upsertClubRecord(meta, Nsid.ATGRP_CONFIG, "self", json("""{"${'$'}type":"org.atgrp.config","joinPolicy":"$joinPolicy"}"""), now)
            upsertClubRecord(meta, POLICY, "self", policy(metaPublic), now)
            upsertClubRecord(members, POLICY, "self", policy(membersPublic), now)
            val homeJson = home?.let { (lat, lng) -> ""","homeLocation":{"lat":$lat,"lng":$lng,"name":"Somewhere"}""" }.orEmpty()
            if (withProfile) {
                upsertClubRecord(
                    clubSpace,
                    Nsid.CLUB_PROFILE,
                    "self",
                    json(
                        """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":[${sports.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z","unlisted":$unlisted$homeJson}""",
                    ),
                    now,
                )
            }
            upsertClubRecord(
                members,
                Nsid.ATGRP_RULE,
                "3kr1",
                json("""{"${'$'}type":"org.atgrp.rule","title":"No drop","text":"We regroup."}"""),
                now,
            )
            memberships.forEach { (member, roles) ->
                upsertClubRecord(
                    members,
                    Nsid.ATGRP_MEMBERSHIP,
                    member,
                    json(
                        """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z"}""",
                    ),
                    now,
                )
            }
            confirmed.forEach { setConfirmation(club, Did(it), "3m1", present = true, now = now) }
            updateClubAccess(club, members, synced = membersSynced, now = now)
        }

    protected fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    protected fun policy(public: Boolean) =
        json("""{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":$public}}""")

    protected fun profile(did: String) =
        commit(did, Nsid.ACTOR_PROFILE, "self", """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"${did.substringAfterLast(':')}"}""")

    protected suspend fun HttpClient.query(nsid: String, query: String, viewer: String?): HttpResponse =
        get("/xrpc/$nsid?$query") {
            viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
        }

    protected inline fun <reified T> decode(text: String, serializer: kotlinx.serialization.KSerializer<T>): T =
        AtJson.decodeFromString(serializer, text)

    /**
     * [author]'s activity [rkey] started on October [day] (or [month]): in their repo when public, else in their [tier] space, with the
     * figures given.
     */
    @Suppress("LongParameterList")
    protected fun post(
        author: String,
        rkey: String,
        day: Int,
        tier: String = Visibility.PUBLIC,
        clubsHidden: Boolean = false,
        sport: String = "run",
        subSport: String? = null,
        distance: Long? = null,
        movingTime: Long? = null,
        elevationGain: Long? = null,
        elapsedTime: Long = 1800,
        month: Int = 10,
    ) {
        val date = "2026-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
        val figures =
            listOfNotNull(
                    subSport?.let { """"subSport":"$it"""" },
                    distance?.let { "\"distance\":$it" },
                    movingTime?.let { "\"movingTime\":$it" },
                    elevationGain?.let { "\"elevationGain\":$it" },
                    "\"clubsHidden\":true".takeIf { clubsHidden },
                )
                .joinToString("") { ",$it" }
        val json =
            """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"$sport","startedAt":"${date}T07:00:00Z","elapsedTime":$elapsedTime,""" +
                """"createdAt":"${date}T07:31:00Z"$figures}"""
        if (tier == Visibility.PUBLIC) commit(author, Nsid.FEED_ACTIVITY, rkey, json)
        else selfWrite(SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, tier), Nsid.FEED_ACTIVITY, rkey, json)
    }

    protected fun selfWrite(space: SpaceUri, collection: String, rkey: String, json: String) = runBlocking {
        indexer.spaceWrite(space, collection, rkey, "bafy$rkey", AtJson.parseToJsonElement(json).jsonObject)
    }

    protected fun follow(author: String, subject: String) =
        commit(
            author,
            Nsid.GRAPH_FOLLOW,
            "3kf${author.last()}${subject.last()}",
            """{"subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    protected fun mute(author: String, subject: String) =
        selfWrite(
            space(author, AthleteSpace.INTERACTIONS),
            Nsid.GRAPH_MUTE,
            subject,
            """{"${'$'}type":"${Nsid.GRAPH_MUTE}","subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    protected fun clubPrefs(
        author: String,
        hidden: List<String> = emptyList(),
        tier: String = AthleteSpace.SELF,
        statsHidden: Boolean? = null,
        statsHiddenClubs: List<String>? = null,
    ) {
        val stats =
            listOfNotNull(
                    statsHidden?.let { """"statsHidden":$it""" },
                    statsHiddenClubs?.let { clubs -> """"statsHiddenClubs":[${clubs.joinToString { "\"$it\"" }}]""" },
                )
                .joinToString("") { ",$it" }
        selfWrite(
            space(author, tier),
            Nsid.ACTOR_CLUB_PREFS,
            ClubPrefsRecord.RKEY,
            """{"${'$'}type":"${Nsid.ACTOR_CLUB_PREFS}","hiddenClubs":[${hidden.joinToString { "\"$it\"" }}]$stats,""" +
                """"updatedAt":"2026-10-01T09:00:00Z"}""",
        )
    }

    protected fun label(uri: String, value: String) = runBlocking {
        LabelSources.trusted = listOf(LABELER)
        LabelStore(db, LABELER, null).apply(LABELER, 1, listOf(testLabel(LABELER, uri, value)))
    }

    @AfterTest fun forgetLabelers() = run { LabelSources.trusted = emptyList() }

    protected companion object {
        const val LABELER = "did:plc:labeler"
        const val CLUB = "did:plc:club"
        const val OTHER = "did:plc:other"
        const val DAVE = "did:plc:dave"
        const val POLICY = "com.atproto.space.policy"
    }
}
