@file:Suppress("TooManyFunctions") // The label rules every read applies, each for a known viewer and for one per row.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Labels
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.LabelView
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.compoundOr
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.core.wrapAsExpression
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * The labelers whose stored labels apply (`moderation/labels`), set once at startup from the config. Empty, as with no labeler configured
 * or the subscriber turned off, no stored label applies.
 */
internal object LabelSources {
    @Volatile var trusted: List<String> = emptyList()
}

/** Label values with an effect in the AppView. Every other value is the clients' to show, or ignored. */
internal object LabelValues {
    const val TAKEDOWN = "!takedown"
    const val HIDE = "!hide"
}

/**
 * A trusted, unexpired label [value] on [subject] (a record's AT-URI or an account's DID), correlated to the outer query when [subject] is
 * a column. A label naming a CID applies only while [cid] is that version; one without applies to any.
 */
internal fun labelled(subject: Expression<String>, value: String, cid: Column<String>? = null): Op<Boolean> {
    val sources = LabelSources.trusted
    if (sources.isEmpty()) return Op.FALSE
    return exists(
        Labels.select(Labels.src).where {
            (Labels.uri eq subject) and
                (Labels.value eq value) and
                trustedLabel(sources) and
                (cid?.let { Labels.cid.isNull() or (Labels.cid eq it) } ?: Op.TRUE)
        },
    )
}

/**
 * The `labels` rows with an effect: from one of [sources], the trusted labelers, and unexpired at [now]. Every label predicate and view
 * reads labels through it; callers return early when [sources] is empty, since `IN ()` isn't portable SQL.
 */
private fun trustedLabel(sources: List<String>, now: Long = System.currentTimeMillis()): Op<Boolean> =
    (Labels.src inList sources) and (Labels.exp.isNull() or (Labels.exp greater now))

/**
 * When the trusted labels with one of [values] on any of [subjects] (columns of the outer query; a label naming a CID counts whatever the
 * record's version) stop applying, as of [now]: the latest `exp`, [Long.MAX_VALUE] for one without; SQL null while none applies. Null with
 * no trusted labeler. For a derived row that holds a label's effect until it lapses (`segments/BoardEfforts.kt`), so [labelled]'s rule
 * needs no write when a label expires.
 */
internal fun labelledUntil(subjects: List<Expression<String>>, values: List<String>, now: Long): Expression<Long?>? {
    val sources = LabelSources.trusted
    if (sources.isEmpty()) return null
    val end = Coalesce(Labels.exp, longLiteral(Long.MAX_VALUE)).max()
    return wrapAsExpression(
        Labels.select(end).where {
            subjects.map { Labels.uri eq it }.compoundOr() and (Labels.value inList values) and trustedLabel(sources, now)
        },
    )
}

/**
 * Whether the account [author] is served: its hosting status is active (not [accountInactive]) and it carries no `!takedown`. Correlated to
 * the outer query's author column.
 */
internal fun accountServed(author: Expression<String>): Op<Boolean> =
    not(accountInactive(author)) and not(labelled(author, LabelValues.TAKEDOWN))

/**
 * `actors` under its own name inside [accountInactive] and [signedOutHidden], so a query that is itself over [Actors] (search, member
 * lists, organization views) stays correlated: unaliased, its `actors.did` would bind to the subquery's own row and ask about any account.
 */
private val SubjectActors = Actors.alias("subject_actors")

/** Whether the account [author]'s hosting status isn't active (`actors.status` set). Correlated to the outer query's author column. */
internal fun accountInactive(author: Expression<String>): Op<Boolean> =
    exists(
        SubjectActors.select(SubjectActors[Actors.did]).where {
            (SubjectActors[Actors.did] eq author) and SubjectActors[Actors.status].isNotNull()
        },
    )

/**
 * Whether the athlete [author] keeps themselves from viewers who aren't signed in (profile/signed-out-visibility): their profile's
 * `hideWhenSignedOut`, or Bluesky's `!no-unauthenticated` self-label on their Bluesky profile. Correlated to the outer query's author
 * column; an author with no `actors` row has nothing indexed to hide.
 */
internal fun signedOutHidden(author: Expression<String>): Op<Boolean> =
    exists(
        SubjectActors.select(SubjectActors[Actors.did]).where {
            (SubjectActors[Actors.did] eq author) and
                ((SubjectActors[Actors.signedOutHidden] eq true) or (SubjectActors[Actors.bskyNoUnauthenticated] eq true))
        },
    )

/**
 * Rows by [author] (and, when given, the record [record] at [cid]) that may be served to [viewer]: their author always sees their own;
 * anyone else only while the account is served ([accountServed]) and the record carries no `!takedown`, and a viewer who isn't signed in
 * (null) only while the athlete hasn't opted out of that ([signedOutHidden]). Sits in every branch of [visibleTo], so every lookup, list
 * and count follows it.
 */
internal fun served(viewer: Expression<String>?, author: Column<String>, record: Column<String>?, cid: Column<String>?): Op<Boolean> {
    val served = servedToAll(author, record, cid)
    return if (viewer == null) served and not(signedOutHidden(author)) else (author eq viewer) or served
}

/**
 * Whether the record [record] at [cid] or its [author]'s account carries `!takedown`. Labels only, unlike [served], which also asks the
 * account's hosting status and exempts the author: what decides whether a removed segment or dive site may be handed off and republished
 * (`index/Handoffs.kt`), where a deactivated creator's work still may.
 */
internal fun takenDownByLabel(author: Column<String>, record: Column<String>, cid: Column<String>): Op<Boolean> =
    labelledOnRecordOrAuthor(LabelValues.TAKEDOWN, record, author, cid)

/**
 * A trusted [value] label on the record [record] or on its [author]'s account ([labelled]). With [cid], a label naming a version counts
 * only at that version; without, a label on any version counts, as callers that keep a CID across same-value rewrites need.
 */
internal fun labelledOnRecordOrAuthor(value: String, record: Column<String>, author: Column<String>, cid: Column<String>?): Op<Boolean> =
    labelled(record, value, cid) or labelled(author, value)

/**
 * Served whoever asks: the account is served and the record isn't taken down, with no author's exemption. Not a viewer's rule: a query
 * without a viewer goes through [served] with none, which also leaves out athletes who opted out of being shown signed out.
 */
internal fun servedToAll(author: Column<String>, record: Column<String>? = null, cid: Column<String>? = null): Op<Boolean> {
    val recordServed = record?.let { not(labelled(it, LabelValues.TAKEDOWN, cid)) } ?: Op.TRUE
    return accountServed(author) and recordServed
}

/** [served] for a known [viewer]. */
internal fun served(viewer: Did?, author: Column<String>, record: Column<String>? = null, cid: Column<String>? = null): Op<Boolean> =
    served(viewer?.let { stringParam(it.value) }, author, record, cid)

/**
 * Rows a list may show [viewer]: not carrying `!hide` on the record [record] or on its [author]'s account, unless it's the viewer's own.
 * Lists and counts use it next to `notMuted` / `notBlocked`; direct lookups don't, so a hidden subject stays reachable by URI.
 */
internal fun unhidden(viewer: Did?, author: Column<String>, record: Column<String>? = null): Op<Boolean> =
    unhiddenTo(viewer?.let { stringParam(it.value) }, author, record)

/** [unhidden] for a [viewer] that may vary per row, such as a quote's author in the outer query. */
internal fun unhiddenTo(viewer: Expression<String>?, author: Column<String>, record: Column<String>? = null): Op<Boolean> {
    val shown = not(labelled(author, LabelValues.HIDE)) and (record?.let { not(labelled(it, LabelValues.HIDE)) } ?: Op.TRUE)
    return if (viewer == null) shown else (author eq viewer) or shown
}

/** An account a list may show [viewer]: [served] and [unhidden], for lists of accounts (likers, followers, search). */
internal fun listed(viewer: Did?, account: Column<String>): Op<Boolean> = served(viewer, account) and unhidden(viewer, account)

/**
 * Whether [did]'s account is served whoever asks, for a route that carries no viewer but serves signed-in clients too (avatars, the
 * managing-app callout): [accountServed], with no signed-out opt-out.
 */
internal fun JdbcTransaction.isAccountServedToAll(did: String): Boolean =
    Actors.select(Actors.status).where { Actors.did eq did }.firstOrNull()?.get(Actors.status) == null &&
        !labelledOnly(did, LabelValues.TAKEDOWN)

/**
 * Whether [did]'s account is served to [viewer]: [accountServed] (and not [signedOutHidden] when signed out), or the viewer is the account.
 */
internal fun JdbcTransaction.isAccountServed(did: String, viewer: Did?): Boolean {
    if (viewer?.value == did) return true
    val actor = Actors.select(Actors.status, Actors.signedOutHidden, Actors.bskyNoUnauthenticated).where { Actors.did eq did }.firstOrNull()
    val hiddenSignedOut = viewer == null && actor != null && (actor[Actors.signedOutHidden] || actor[Actors.bskyNoUnauthenticated])
    return actor?.get(Actors.status) == null && !hiddenSignedOut && !labelledOnly(did, LabelValues.TAKEDOWN)
}

/** Whether [subject] carries a trusted, unexpired [value], outside a query. */
internal fun JdbcTransaction.labelledOnly(subject: String, value: String): Boolean =
    LabelSources.trusted.let { sources ->
        sources.isNotEmpty() &&
            Labels.select(Labels.src).where { (Labels.uri eq subject) and (Labels.value eq value) and trustedLabel(sources) }.limit(1).any()
    }

/** Whether [did]'s profile record carries `!takedown`. */
internal fun JdbcTransaction.isProfileTakenDown(did: String): Boolean =
    labelledOnly(AtUri.of(Did(did), Nsid.ACTOR_PROFILE, "self").value, LabelValues.TAKEDOWN)

/**
 * The labels views carry for each of [subjects] (a record's AT-URI with its current CID, or an account's DID with none), in one query: from
 * trusted labelers, unexpired, and for a record only those naming no CID or its current one. Subjects without labels are absent.
 */
internal fun JdbcTransaction.labelViews(subjects: Map<String, String?>): Map<String, List<LabelView>> {
    val sources = LabelSources.trusted
    if (subjects.isEmpty() || sources.isEmpty()) return emptyMap()
    return Labels.select(Labels.src, Labels.uri, Labels.value, Labels.cid)
        .where { (Labels.uri inList subjects.keys) and trustedLabel(sources) }
        .filter { row -> row[Labels.cid].let { it == null || it == subjects[row[Labels.uri]] } }
        .groupBy({ it[Labels.uri] }, { LabelView(Did(it[Labels.src]), value = it[Labels.value]) })
        .mapValues { (_, labels) -> labels.sortedWith(compareBy({ it.src.value }, { it.value })) }
}

/** The labels on [did]'s account and on its profile record, for its profile view; null when there are none. */
internal fun JdbcTransaction.profileLabels(did: String): List<LabelView>? {
    val profile = AtUri.of(Did(did), Nsid.ACTOR_PROFILE, "self").value
    // A profile record label pinned to a CID is checked against none: the AppView doesn't keep the profile's CID.
    return labelViews(mapOf(did to null, profile to null)).values.flatten().ifEmpty { null }
}
