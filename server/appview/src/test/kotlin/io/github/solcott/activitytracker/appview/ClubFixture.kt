package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.ClubPrefsListed
import io.github.solcott.activitytracker.appview.index.ensureClub
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.storeClubHandle
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.CLUB_LABEL_REASON_KEY
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import kotlin.test.AfterTest
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Clubs seeded as their spaces would be, their members' activities and choices, and queries as a viewer: shared by the club tests. */
open class ClubFixture : SpaceSyncFixture() {
    protected val now = clock.now.toEpochMilliseconds()

    /**
     * Seeds a club as its spaces would: about, config, policies, profile, and memberships with confirmations for [confirmed].
     * [membersShown] is the profile's owner switch; [listed] are the members who chose to be listed to non-members (their `actor.clubPrefs`
     * `listedClubs`), every confirmed member by default when the club shows its members.
     */
    @Suppress("LongParameterList")
    protected fun club(
        did: String,
        name: String,
        joinPolicy: String = JoinPolicy.APPROVAL,
        metaPublic: Boolean = true,
        membersShown: Boolean = false,
        unlisted: Boolean = false,
        sports: List<String> = listOf("ride"),
        home: Pair<Int, Int>? = null,
        memberships: Map<String, List<String>> = emptyMap(),
        confirmed: Set<String> = memberships.keys,
        withProfile: Boolean = true,
        membersSynced: Boolean = true,
        listed: Set<String> = if (membersShown) confirmed else emptySet(),
        kind: String? = null,
        org: String? = null,
    ) =
        transaction(db) {
            val club = Did(did)
            val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
            val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
            val clubSpace = SpaceUri.of(club, Nsid.SPACE_CLUB, "self")
            ensureClub(club, now)
            storeClubHandle(club, "${did.substringAfterLast(':')}.clubs.test", now + 1.days.inWholeMilliseconds)
            upsertClubRecord(meta, Nsid.ATGRP_ABOUT, "self", json("""{"${'$'}type":"org.atgrp.about","displayName":"$name"}"""), now)
            upsertClubRecord(meta, Nsid.ATGRP_CONFIG, "self", json("""{"${'$'}type":"org.atgrp.config","joinPolicy":"$joinPolicy"}"""), now)
            upsertClubRecord(meta, POLICY, "self", policy(metaPublic), now)
            upsertClubRecord(members, POLICY, "self", policy(false), now)
            val homeJson =
                home?.let { (lat, lng) -> ""","homeLocation":{"lat":$lat,"lng":$lng,"name":"Somewhere"}""" }.orEmpty() +
                    kind?.let { ""","kind":"$it"""" }.orEmpty() +
                    org?.let { ""","org":"$it"""" }.orEmpty()
            if (withProfile) {
                upsertClubRecord(
                    clubSpace,
                    Nsid.CLUB_PROFILE,
                    "self",
                    json(
                        """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":[${sports.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z","unlisted":$unlisted,"membersShown":$membersShown$homeJson}""",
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
            listed.forEach { listMember(it, club = did) }
        }

    /** [member] chooses to be listed to non-members of [club], as their `actor.clubPrefs` `listedClubs` would. */
    protected fun listMember(member: String, club: String) =
        transaction(db) {
            ClubPrefsListed.insertIgnore {
                it[ClubPrefsListed.did] = member
                it[clubDid] = club
            }
        }

    /** [member] stops being listed to non-members of [club]. */
    protected fun unlistMember(member: String, club: String) =
        transaction(db) {
            ClubPrefsListed.deleteWhere { (did eq member) and (clubDid eq club) }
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

    @Suppress("LongParameterList") // Each field of the record, defaulted, so a test names only those it sets.
    protected fun clubPrefs(
        author: String,
        hidden: List<String> = emptyList(),
        tier: String = AthleteSpace.SELF,
        statsHidden: Boolean? = null,
        statsHiddenClubs: List<String>? = null,
        listedClubs: List<String>? = null,
    ) {
        val stats =
            listOfNotNull(
                    statsHidden?.let { """"statsHidden":$it""" },
                    statsHiddenClubs?.let { clubs -> """"statsHiddenClubs":[${clubs.joinToString { "\"$it\"" }}]""" },
                    listedClubs?.let { clubs -> """"listedClubs":[${clubs.joinToString { "\"$it\"" }}]""" },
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

    /** [author] deletes their club choices record from [tier]. */
    protected fun deleteClubPrefs(author: String, tier: String = AthleteSpace.SELF) = runBlocking {
        indexer.spaceDelete(space(author, tier), Nsid.ACTOR_CLUB_PREFS, ClubPrefsRecord.RKEY)
    }

    /** The club's label [value] at [rkey] in [space] about [subject]; false when the AppView refused it as outside the club. */
    protected fun clubLabel(space: SpaceUri, rkey: String, subject: String, value: String, reason: String? = null): Boolean = runCatching {
        val why = reason?.let { ""","${CLUB_LABEL_REASON_KEY}":$it""" }.orEmpty()
        transaction(db) {
            upsertClubRecord(
                space,
                Nsid.LABEL_RECORD,
                rkey,
                json("""{"${'$'}type":"${Nsid.LABEL_RECORD}","uri":"$subject","val":"$value","cts":"2026-10-14T09:00:00Z"$why}"""),
                now,
            )
        }
    }
        .isSuccess

    /** The space URI of [author]'s record [collection]/[rkey] in [space]. */
    protected fun inSpace(space: SpaceUri, author: String, collection: String, rkey: String) =
        space.record(Did(author), collection, rkey).value

    protected fun label(uri: String, value: String) = applyTestLabel(db, LABELER, uri, value)

    @AfterTest fun forgetLabelers() = run { LabelSources.trusted = emptyList() }

    protected companion object {
        const val LABELER = "did:plc:labeler"
        const val CLUB = "did:plc:club"
        const val OTHER = "did:plc:other"
        const val DAVE = "did:plc:dave"
        const val POLICY = "com.atproto.space.policy"
    }
}
