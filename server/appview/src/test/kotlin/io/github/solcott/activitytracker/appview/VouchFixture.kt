package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.VouchRegion
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.coroutines.runBlocking

/**
 * Delegated verification's cast (clubs/delegated-verification): NICA, a trusted root account at its own domain; the Utah League and Park
 * City Composite, organization clubs in Utah; and an Idaho team. Alice owns the league and the team.
 */
open class VouchFixture : IdentityFixture() {
    protected val nica = "did:plc:nica"
    protected val league = "did:plc:utahleague"
    protected val pcc = "did:plc:pcc"
    protected val idaho = "did:plc:boiseteam"

    protected val utah =
        VouchRegion(
            "Utah",
            """{"type":"Polygon","coordinates":[[[-114.05,37.0],[-109.04,37.0],[-109.04,42.0],[-114.05,42.0],[-114.05,37.0]]]}""",
        )

    /** NICA's account, an organization of [kind] at `nica.org`. */
    protected fun nicaAccount(kind: String = OrganizationKind.LEAGUE) = orgAccount(nica, "nica.org", "NICA", kind)

    /** [did]'s account named [name] at [handle], declared an organization of [kind], naming [club] as the club acting for it. */
    protected fun orgAccount(did: String, handle: String, name: String, kind: String, club: String? = null) {
        athlete(did, handle, name)
        commit(
            did,
            Nsid.ACTOR_ORGANIZATION,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_ORGANIZATION}","kind":"$kind",${club?.let { """"club":"$it",""" }.orEmpty()}""" +
                """"createdAt":"2026-11-01T00:00:00Z"}""",
        )
    }

    /** An organization club of [kind] named [name] at [handle], its home at [home] (degrees), Alice its owner. */
    @Suppress("LongParameterList")
    protected fun orgClub(
        did: String,
        name: String,
        handle: String,
        kind: String,
        home: Pair<Double, Double>? = null,
        metaPublic: Boolean = true,
    ) {
        club(did, name, metaPublic = metaPublic, memberships = mapOf(alice to listOf(ClubRole.OWNER)))
        setKind(did, kind, home)
        setClubHandle(did, handle)
    }

    /** Rewrites [club]'s profile as [kind], at [home], naming the organization account [org]. */
    protected fun setKind(club: String, kind: String, home: Pair<Double, Double>? = null, org: String? = null) = runBlocking {
        val homeJson = home?.let { (lat, lng) ->
            ""","homeLocation":{"lat":${(lat * E7).toInt()},"lng":${(lng * E7).toInt()},"name":"Home"}"""
        }
        db.tx {
            upsertClubRecord(
                SpaceUri.of(Did(club), Nsid.SPACE_CLUB, "self"),
                Nsid.CLUB_PROFILE,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],"kind":"$kind",""" +
                        """${org?.let { """"org":"$it",""" }.orEmpty()}"createdAt":"2026-10-14T07:00:00Z"${homeJson.orEmpty()}}""",
                ),
                now,
            )
        }
    }

    /** Trusts NICA for [kinds] with one level of delegation by default, in [region] (anywhere when null). */
    protected fun trustNica(
        kinds: Set<String> = setOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM),
        depth: Int = 1,
        region: VouchRegion? = null,
    ) = runBlocking {
        trust(nica, "NICA")
        operations.setVouchTrust(Did(nica), kinds, depth, region)
    }

    /** [author]'s `actor.vouch` of [subject] as [handle], [name] and [kind]; null [handle] deletes it. */
    @Suppress("LongParameterList")
    protected fun vouch(
        author: String,
        subject: String,
        handle: String?,
        name: String = "",
        kind: String = OrganizationKind.TEAM,
        relation: String = VouchRelation.TEAM,
        mayVouch: List<String>? = null,
        rkey: String = subject,
        at: String = "2026-03-03T10:00:00Z",
    ) =
        commit(
            author,
            Nsid.ACTOR_VOUCH,
            rkey,
            handle?.let {
                val may = mayVouch?.let { kinds -> ""","mayVouch":[${kinds.joinToString { k -> "\"$k\"" }}]""" }.orEmpty()
                """{"${'$'}type":"${Nsid.ACTOR_VOUCH}","subject":"$subject","handle":"$it","displayName":"$name",""" +
                    """"kind":"$kind","relation":"$relation"$may,"createdAt":"$at"}"""
            },
        )

    /** The whole chain: NICA trusted for leagues and teams, the league vouched for by NICA with teams to vouch, PCC by the league. */
    protected fun chain(region: VouchRegion? = null) {
        nicaAccount()
        trustNica(region = region)
        orgClub(league, "Utah League", "utahmtb.org", OrganizationKind.LEAGUE, home = 40.76 to -111.89)
        orgClub(pcc, "Park City Composite", "pcmtb.bsky.social", OrganizationKind.TEAM, home = 40.65 to -111.5)
        vouch(
            nica,
            league,
            "utahmtb.org",
            "Utah League",
            kind = OrganizationKind.LEAGUE,
            relation = VouchRelation.MEMBER,
            mayVouch = listOf(OrganizationKind.TEAM),
        )
        vouch(league, pcc, "pcmtb.bsky.social", "Park City Composite")
    }

    private companion object {
        const val E7 = 1e7
    }
}
