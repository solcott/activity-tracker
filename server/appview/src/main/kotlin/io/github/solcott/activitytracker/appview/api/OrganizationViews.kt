package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.orgClassesOf
import io.github.solcott.activitytracker.appview.segments.orgIdentitiesOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Each of [dids] that is an organization (clubs/organization-accounts) as other views name it: an account by its profile's name and avatar,
 * and only while it's served ([accountServed]: none taken down or deactivated), a club as a signed-out reader sees it and only while it
 * isn't taken down ([clubNotTakenDown]), each with its domain and class while its domain verifies. Public, the same for everyone.
 */
internal fun JdbcTransaction.organizationViewsOf(
    dids: Collection<String>,
    domains: ClubDomains,
    avatars: AvatarUrls,
    clubImages: ClubImageUrls,
): Map<String, OrganizationView> {
    val identities = orgIdentitiesOf(dids)
    if (identities.isEmpty()) return emptyMap()
    val classes = orgClassesOf(identities.mapValues { it.value.handle }, domains)
    val accounts = namedAccountsOf(identities.keys.toList(), avatars)
    // An account taken down or no longer active isn't named anywhere it would stand as an organization.
    val served =
        accounts.keys
            .toList()
            .inChunks { chunk ->
                Actors.select(Actors.did).where { (Actors.did inList chunk) and accountServed(Actors.did) }.map { it[Actors.did] }
            }
            .toSet()
    val clubs = namedClubsOf(identities.keys.filter { it !in accounts }, clubImages)
    // Reserved names and outside verifications (identity/reserved-names, identity/outside-verifications): a withheld name shows as nothing.
    val shown = shownIdentities((accounts.values + clubs.values).map { it.identity })
    val vouched = vouchedCounts(identities.keys)
    return identities
        .filterKeys { if (it in accounts) it in served else it in clubs }
        .mapValues { (did, identity) ->
            val named = accounts[did] ?: clubs[did]
            val shownIdentity = shown[did]
            val orgClass = classes[did]
            OrganizationView(
                Did(did),
                handle = Handle(identity.handle),
                kind = identity.kind,
                displayName = named?.shownName?.takeUnless { shownIdentity?.nameReserved == NameReserved.NAME },
                avatar = named?.avatar,
                domain = domains.of(identity.handle)?.let(::Handle),
                organizationClass = orgClass?.value,
                classSource = orgClass?.source,
                verifiedBy = shownIdentity?.verifiedBy,
                nameReserved = shownIdentity?.nameReserved,
                vouched = vouched[did],
            )
        }
}

/** An organization's identity, the name a signed-out reader sees, and its avatar. */
private class Named(val identity: IdentityOf, val shownName: String?, val avatar: String?)

/** Each of [dids] that is an indexed account, with its profile's name and avatar. */
private fun namedAccountsOf(dids: List<String>, avatars: AvatarUrls): Map<String, Named> =
    dids
        .inChunks { chunk ->
            Actors.select(Actors.did, Actors.handle, Actors.displayName, Actors.avatarCid)
                .where { Actors.did inList chunk }
                .map {
                    it[Actors.did] to
                        Named(
                            IdentityOf(it[Actors.did], it[Actors.handle], it[Actors.displayName]),
                            shownName = it[Actors.displayName],
                            avatar = avatars.url(it[Actors.did], it[Actors.avatarCid]),
                        )
                }
        }
        .toMap()

/** Each of [dids] that is a club not taken down, as a signed-out reader sees it. */
private fun namedClubsOf(dids: List<String>, clubImages: ClubImageUrls): Map<String, Named> =
    dids
        .inChunks { chunk ->
            Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName, Clubs.avatarCid, Clubs.metaPublic)
                .where { (Clubs.did inList chunk) and clubNotTakenDown(Clubs.did) }
                .map {
                    it[Clubs.did] to
                        Named(
                            clubIdentityOf(it, seen = it[Clubs.metaPublic]),
                            shownName = clubNameShown(it, seen = it[Clubs.metaPublic]),
                            avatar = clubImages.clubImageOf(it, it[Clubs.avatarCid]),
                        )
                }
        }
        .toMap()
