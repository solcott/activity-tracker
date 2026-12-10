package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.FormyActivities
import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SharedFrom
import io.github.solcott.activitytracker.lexicon.formy.FormyActivities as FormyConversion
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.isDayPrecision
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Shared activities (feed/formy-activities): other apps' `space.for-my.activity` records, served beside the athlete's own activities as an
// `activityView` with `sharedFrom`, only to clients that name ClientFeatures.SHARED_ACTIVITIES.

/** Whether a client sending [features] is served shared activities. */
internal fun servesShared(features: Set<String>): Boolean = ClientFeatures.SHARED_ACTIVITIES in features

/**
 * The shared rows [viewer] may be shown: none the athlete's own activity stands for ([notStoodFor]), and only while [recordShownTo] admits
 * the record (blocks, takedowns, `!hide`). An athlete's activities and `getActivity` show them; mutes don't apply there.
 */
internal fun formyShownTo(viewer: Did?): Op<Boolean> =
    notStoodFor() and recordShownTo(viewer, FormyActivities.authorDid, FormyActivities.uri, FormyActivities.cid)

/** [formyShownTo], less the authors [viewer] mutes ([recordListedTo]): the shared rows their timeline lists. */
internal fun formyListedTo(viewer: Did?): Op<Boolean> =
    notStoodFor() and recordListedTo(viewer, FormyActivities.authorDid, FormyActivities.uri, FormyActivities.cid)

/**
 * No activity of the athlete's own stands for the shared row: none at its rkey ([FormyActivities.activityUri], held at any tier, so never
 * through `visibleTo`) and none paired with it ([FormyActivities.pairedWith]).
 */
private fun notStoodFor(): Op<Boolean> =
    FormyActivities.pairedWith.isNull() and
        notExists(Activities.select(Activities.uri).where { Activities.uri eq FormyActivities.activityUri })

/**
 * Views of shared [rows]: only what each record holds ([FormyConversion.asActivity]), with no counts, viewer state, details, gear, group,
 * recordings or members, and `sharedFrom` naming only the record's client id for now: [named] fills in the app, outside the transaction.
 */
internal fun JdbcTransaction.formyViews(rows: List<ResultRow>, avatars: AvatarUrls): List<ActivityView> {
    if (rows.isEmpty()) return emptyList()
    val authors = basicProfiles(rows.map { it[FormyActivities.authorDid] }, avatars)
    val labels = labelViews(rows.associate { it[FormyActivities.uri] to it[FormyActivities.cid] })
    return rows.mapNotNull { row ->
        val uri = row[FormyActivities.uri]
        val record = AtJson.decodeFromString(FormyActivityRecord.serializer(), row[FormyActivities.record])
        val kind = ActivityType(row[FormyActivities.sport], row[FormyActivities.subSport])
        ActivityView(
            uri = AtUri(uri),
            cid = Cid(row[FormyActivities.cid]),
            author = authors[row[FormyActivities.authorDid]] ?: return@mapNotNull null,
            record = FormyConversion.asActivity(record, kind),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.fromEpochMilliseconds(row[FormyActivities.indexedAt]),
            labels = labels[uri],
            sharedFrom = SharedFrom(clientId = row[FormyActivities.clientId], dateOnly = record.isDayPrecision.takeIf { it }),
        )
    }
}

/**
 * [views] with each shared one's app named from its client metadata ([FormyClients.app]): its name and the record's page there, or every
 * field absent ("Another app") when it names no app or its metadata fails. Each distinct app is asked once, all at once.
 */
internal suspend fun FormyClients?.named(views: List<ActivityView>): List<ActivityView> {
    val shared = views.mapNotNull { it.sharedFrom?.clientId }
    val apps = if (this == null || shared.isEmpty()) emptyMap() else apps(shared)
    return views.map { view ->
        val from = view.sharedFrom ?: return@map view
        val app = from.clientId?.let(apps::get)
        val rkey = view.uri.rkey
        view.copy(
            sharedFrom =
                SharedFrom(
                    clientId = app?.clientId,
                    name = app?.name,
                    url = if (app != null && rkey != null) app.linkTo(view.author.did.value, rkey) else null,
                    dateOnly = from.dateOnly,
                ),
        )
    }
}
