package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.ProfileDetailRules
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.FollowApprovals
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.anyFrom
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.select

/**
 * The details of [actor] (an `actors` row) from their profile record: the public ones, all the AppView has. Details an athlete marks
 * Mutuals or Only me live in their own tier spaces, which clients read directly; the AppView stores none.
 */
internal fun publicDetails(actor: ResultRow): ProfileDetails? =
    ProfileDetails(
            location =
                Location(locality = actor[Actors.locality], region = actor[Actors.region], country = actor[Actors.country]).takeUnless {
                    it == Location()
                },
            birthDate = actor[Actors.birthDate],
            gender = actor[Actors.gender],
            weight = actor[Actors.weightGrams],
            height = actor[Actors.heightMm],
            training = ProfileDetailRules.decodeTraining(actor[Actors.training]),
        )
        .takeUnless { it == ProfileDetails() }

/** Whether [a] and [b] effectively follow each other in this app's follow graph: who reads a `mutuals` space and sees Mutuals streams. */
internal fun JdbcTransaction.isMutual(a: String, b: String): Boolean = follows(a, b) && follows(b, a)

/** Whether [author]'s follow of [subject] is effective ([effectiveFollow]): who reads a `followers` space and sees Followers streams. */
internal fun JdbcTransaction.follows(author: String, subject: String): Boolean =
    !Follows.select(Follows.uri).where { effectivelyFollows(stringParam(author), stringParam(subject)) }.limit(1).empty()

/** A [Follows] row of [author]'s for [subject] that counts ([effectiveFollow]): [follows] for expressions, such as a pair's columns. */
internal fun effectivelyFollows(author: Expression<String>, subject: Expression<String>): Op<Boolean> =
    (Follows.authorDid eq author) and (Follows.subjectDid eq subject) and effectiveFollow()

/**
 * [author]'s [Follows] rows that count ([effectiveFollow]): the where-clause of [effectivelyFollowedBy], for queries that read more of
 * them.
 */
internal fun effectivelyFollowing(author: String): Op<Boolean> = (Follows.authorDid eq author) and effectiveFollow()

/** The accounts [author] effectively follows ([effectiveFollow]), as a subquery: they may follow more than a query takes parameters. */
internal fun effectivelyFollowedBy(author: String): Query = Follows.select(Follows.subjectDid).where { effectivelyFollowing(author) }

/** The accounts that effectively follow [subject] ([effectiveFollow]), as a subquery: [effectivelyFollowedBy]'s mirror. */
internal fun effectiveFollowersOf(subject: String): Query =
    Follows.select(Follows.authorDid).where { (Follows.subjectDid eq subject) and effectiveFollow() }

/**
 * Rows whose [author] is [viewer] or an account the viewer effectively follows ([effectivelyFollowedBy]): whose rows a timeline or a
 * following board takes. [FollowSet.ownOrAdmits] over the subquery.
 */
internal fun ownOrFollowed(author: Column<String>, viewer: String): Op<Boolean> = FollowSet(viewer, null).ownOrAdmits(author)

/**
 * The athletes [viewer] effectively follows, for one statement of a request: [effectivelyFollowedBy] as a subquery, which the statement
 * rebuilds, or, with [listed], the list the request read once ([TimelineWalk]), sent as one array parameter, so it's never too long for a
 * query's parameters (timeline-p95 D4). Both admit the same rows through [ownOrAdmits]: the list leaves out a follow of the viewer
 * themself, which the subquery keeps, so [admits] alone would differ for them and stays private.
 */
internal class FollowSet(private val viewer: String, private val listed: List<String>?) {
    private fun admits(author: Column<String>): Op<Boolean> =
        if (listed == null) author inSubQuery effectivelyFollowedBy(viewer) else author eq anyFrom(listed, TextColumnType())

    /** The viewer's own rows, or an author it [admits]: [ownOrFollowed], from the list when this set has one. */
    fun ownOrAdmits(author: Column<String>): Op<Boolean> = (author eq viewer) or admits(author)
}

/**
 * True for a `follows` row that counts: its subject's policy is open (no `approve` on their actor row, or no row at all), or the subject
 * approved its author, and neither blocks the other ([blocked]). Every query that reads `follows` for anything but the viewer's own follow
 * record ANDs this in, so a pending or blocked follow never reaches a timeline, a count, a list or a space. It's a correlated subquery on
 * the outer `follows` row, so it holds whichever of the follow and the approval (or block) was indexed first, and a policy change needs no
 * rewrite.
 */
internal fun effectiveFollow(): Op<Boolean> =
    (notExists(Actors.select(Actors.did).where { (Actors.did eq Follows.subjectDid) and (Actors.followPolicy eq FollowPolicy.APPROVE) }) or
        exists(
            FollowApprovals.select(FollowApprovals.uri).where {
                (FollowApprovals.authorDid eq Follows.subjectDid) and (FollowApprovals.subjectDid eq Follows.authorDid)
            },
        )) and not(blocked(Follows.authorDid, Follows.subjectDid))

/**
 * A follow whose [other] side [viewer] may be shown: [effectiveFollow] and [accountShownTo]. Follower and follow lists and their counts
 * both use it, so a count never hints at an account the list leaves out.
 */
internal fun followShownTo(viewer: Did?, other: Column<String>): Op<Boolean> = effectiveFollow() and accountShownTo(viewer, other)

/**
 * [viewer]'s follow of [did], effective or not, and whether it still waits for [did]'s approval; and [did]'s follow of [viewer], only when
 * effective, so a client can skip a `mutuals` read the PDS would refuse. It is one account's [viewerStates], so a list row matches
 * getProfile; empty on the viewer's own profile.
 */
internal fun JdbcTransaction.viewerState(viewer: String, did: String): ProfileViewerState =
    viewerStates(Did(viewer), listOf(did))[did] ?: ProfileViewerState()
