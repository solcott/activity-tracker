@file:Suppress("TooManyFunctions") // An activity's indexing and the small row checks the indexer shares.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.ProfileDetailRules
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.ActivityGear
import io.github.solcott.activitytracker.appview.db.ActivityMediaBlobs
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.ActivityZones
import io.github.solcott.activitytracker.appview.db.GearItems
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.Origins
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.RecordShadows
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.placeTierRow
import io.github.solcott.activitytracker.data.activity.figure
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivitySensor
import io.github.solcott.activitytracker.lexicon.app.ActivityZonesRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.MAX_PERCENT
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.MIN_UTC_OFFSET
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.isNoWiderThan
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.narrowestByOrNull
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.app.takesTicks
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.activity` records, and the placing of activities and their zones by origin, which the Indexer hands off here.

/**
 * [placement]'s copy of an activity, its zones, a gear item or a post: decoded, then indexed as the row unless another origin's narrower
 * copy holds it ([place]). Streams and details aren't placed: each tier's copy is a row of its own.
 */
@Suppress("LongParameterList") // The record, and where it's from.
internal fun JdbcTransaction.upsertPlaced(
    collection: String,
    author: Did,
    uri: AtUri,
    cid: String,
    json: JsonObject,
    placement: Placement,
    now: Long,
) {
    if (collection == Nsid.FEED_ACTIVITY) {
        val record = decodeKeepingReadablePictures(ActivityRecord.serializer(), json)
        place(collection, uri, cid, json, placement, placement.visibility, now) { upsertActivity(record, author, uri, cid, placement, now) }
    } else if (collection == Nsid.FEED_ACTIVITY_ZONES) {
        val record = AtJson.decodeFromJsonElement(ActivityZonesRecord.serializer(), json)
        place(collection, uri, cid, json, placement, placement.visibility, now) {
            upsertZones(record, author, uri, cid, json, placement, now)
        }
    } else if (collection == Nsid.GEAR_ITEM) {
        upsertGear(author, uri, cid, json, placement, now)
    } else if (collection == Nsid.GOAL_GOAL) {
        upsertGoal(author, uri, cid, json, placement, now)
    } else if (collection == Nsid.FEED_POST) {
        upsertPost(author, uri, cid, json, placement, now)
    } else {
        error("$collection isn't placed by origin")
    }
}

/** Removes and returns the narrowest copy of [uri] another origin holds in [RecordShadows], if any. */
internal fun JdbcTransaction.takeShadow(uri: AtUri): ResultRow? {
    val next =
        RecordShadows.selectAll()
            .where { RecordShadows.uri eq uri.value }
            .let { shadows -> Visibility.narrowestByOrNull(shadows) { Placement.of(it[RecordShadows.origin]).visibility } } ?: return null
    RecordShadows.deleteWhere { (RecordShadows.uri eq uri.value) and (origin eq next[RecordShadows.origin]) }
    return next
}

/**
 * Makes [placement]'s copy of [uri], served at [visibility], the indexed row by running [write], unless another origin's narrower copy
 * holds the row: then this one waits in [RecordShadows]. A wider copy holding the row steps aside into [RecordShadows] instead.
 */
@Suppress("LongParameterList") // The copy, where it's from, and how to write it.
internal fun JdbcTransaction.place(
    collection: String,
    uri: AtUri,
    cid: String,
    json: JsonObject,
    placement: Placement,
    visibility: String,
    now: Long,
    write: JdbcTransaction.() -> Unit,
) {
    val held = heldCopy(collection, uri)
    if (held != null && held.origin != placement.origin) {
        if (Visibility.isNoWiderThan(held.visibility, visibility)) {
            shadow(uri, placement.origin, collection, visibility, cid, AtJson.encodeToString(JsonObject.serializer(), json), now)
            return
        }
        held.record?.let { shadow(uri, held.origin, collection, held.visibility, held.cid, it, now) }
    }
    RecordShadows.deleteWhere { (RecordShadows.uri eq uri.value) and (origin eq placement.origin) }
    write()
}

internal fun JdbcTransaction.heldCopy(collection: String, uri: AtUri): HeldCopy? =
    when (collection) {
        Nsid.FEED_ACTIVITY ->
            Activities.selectAll()
                .where { Activities.uri eq uri.value }
                .singleOrNull()
                ?.let { HeldCopy(it[Activities.origin], it[Activities.visibility], it[Activities.cid], it[Activities.record]) }
        Nsid.FEED_ACTIVITY_ZONES ->
            ActivityZones.selectAll()
                .where { ActivityZones.uri eq uri.value }
                .singleOrNull()
                ?.let { HeldCopy(it[ActivityZones.origin], it[ActivityZones.visibility], it[ActivityZones.cid], it[ActivityZones.record]) }
        Nsid.GEAR_ITEM ->
            GearItems.selectAll()
                .where { GearItems.uri eq uri.value }
                .singleOrNull()
                ?.let { HeldCopy(it[GearItems.origin], it[GearItems.visibility], it[GearItems.cid], it[GearItems.record]) }
        Nsid.GOAL_GOAL ->
            Goals.selectAll()
                .where { Goals.uri eq uri.value }
                .singleOrNull()
                ?.let { HeldCopy(it[Goals.origin], it[Goals.visibility], it[Goals.cid], it[Goals.record]) }
        Nsid.FEED_POST ->
            Posts.selectAll()
                .where { Posts.uri eq uri.value }
                .singleOrNull()
                ?.let { HeldCopy(it[Posts.origin], it[Posts.visibility], it[Posts.cid], it[Posts.record]) }
        else -> null
    }

@Suppress("LongParameterList") // One column each.
private fun JdbcTransaction.shadow(
    uri: AtUri,
    origin: String,
    collection: String,
    visibility: String,
    cid: String,
    record: String,
    now: Long,
) {
    RecordShadows.upsert {
        it[RecordShadows.uri] = uri.value
        it[RecordShadows.origin] = origin
        it[RecordShadows.collection] = collection
        it[RecordShadows.visibility] = visibility
        it[RecordShadows.cid] = cid
        it[RecordShadows.record] = record
        it[indexedAt] = now
    }
}

@Suppress("LongParameterList", "LongMethod") // The record, and where it's from; then each part it claims.
private fun JdbcTransaction.upsertActivity(
    record: ActivityRecord,
    author: Did,
    uri: AtUri,
    cid: String,
    placement: Placement,
    now: Long,
) {
    val photos = boundedPhotos(record.media)
    // Untrusted: a copy names another athlete's activity, which must fit the column; whether it pairs is up to an invite (copyIndexed).
    val copyOf =
        record.copyOf
            ?.takeIf { of -> of.authority != author.value && of.collection == Nsid.FEED_ACTIVITY && of.rkey != null }
            ?.value
            ?.takeIf { of -> of.length <= MAX_URI_LENGTH }
    val firstIndexed = !activityIndexed(uri.value)
    val description = publishedText(record.description, record.descriptionFacets, ActivityRecord.MAX_DESCRIPTION_GRAPHEMES)
    Activities.upsert {
        it[Activities.uri] = uri.value
        it[Activities.cid] = cid
        it.placeTierRow(Activities, author, placement)
        it[Activities.record] =
            AtJson.encodeToString(
                ActivityRecord.serializer(),
                boundedPictures(record)
                    .copy(
                        title = record.title?.let { t -> ActivityRecord.clampText(t, ActivityRecord.MAX_TITLE_GRAPHEMES) },
                        description = description?.text,
                        descriptionFacets = description?.facets,
                        sensors = boundedSensors(record.sensors),
                        dive = boundedDive(record.dive),
                        media = photos,
                        // Untrusted: an offset no zone has is dropped, counts that can't be are too.
                        utcOffset = record.utcOffset?.takeIf { o -> o in ActivityRecord.MIN_UTC_OFFSET..ActivityRecord.MAX_UTC_OFFSET },
                        recordedStart = boundedRecordedStart(record.recordedStart),
                        cycles = record.cycles?.takeIf { c -> c >= 0 },
                        recordedDistance = record.recordedDistance?.takeIf { d -> d >= 0 },
                        recordedPoolLength = record.recordedPoolLength?.takeIf { p -> p >= 0 },
                        typedFigures = boundedMarks(record.typedFigures) { figure -> record.figure(figure) != null },
                        avgStrokeDistance = record.avgStrokeDistance?.takeIf { d -> d >= 0 },
                        // The feed card's previews (feed/feed-cards): the lexicon's length, nothing negative.
                        lapSpeeds = boundedPreview(record.lapSpeeds),
                        depthProfile = boundedPreview(record.depthProfile),
                        skiRuns =
                            record.skiRuns?.take(ActivityRecord.MAX_PREVIEW)?.map { r ->
                                SkiRun(r.elapsed.coerceAtLeast(0), descent = r.descent.coerceAtLeast(0))
                            },
                        cardPreview = record.cardPreview?.take(ActivityRecord.MAX_CARD_PREVIEW_LENGTH),
                        // The AppView ignores ticks on an activity that doesn't take them (climbing/route-ticks), so it serves none.
                        ticks = boundedTicks(record.ticks).takeIf { ActivityRecord.takesTicks(record.sport, record.subSport) },
                    ),
            )
        it[sport] = record.sport.take(MAX_SPORT_LENGTH)
        it[subSport] = record.subSport?.take(MAX_SPORT_LENGTH)
        it[startedAt] = record.startedAt.toEpochMilliseconds()
        it.setPosition(record, now)
        it[indexedAt] = now
        it.setSummary(ActivitySummary.of(record))
        // Untrusted: a recording links only to another of its author's activities, and must fit the column.
        it[recordingOf] =
            record.recordingOf
                ?.takeIf { of -> of.authority == author.value && of.collection == Nsid.FEED_ACTIVITY && of.rkey != null && of != uri }
                ?.value
                ?.takeIf { of -> of.length <= MAX_URI_LENGTH }
        it[Activities.copyOf] = copyOf
        it[clubsHidden] = record.clubsHidden == true
        it[statSport] = ClubStatSport.of(record.sport, record.subSport)
    }
    ActivityMediaBlobs.deleteWhere { activityUri eq uri.value }
    ActivityMediaBlobs.batchInsert(photos.orEmpty().withIndex()) { (position, photo) ->
        this[ActivityMediaBlobs.activityUri] = uri.value
        this[ActivityMediaBlobs.sortIndex] = position
        this[ActivityMediaBlobs.authorDid] = author.value
        this[ActivityMediaBlobs.cid] = photo.image.ref.link
        this[ActivityMediaBlobs.mimeType] = photo.image.mimeType
    }
    ActivityMembers.deleteWhere { combinedUri eq uri.value }
    // Untrusted: a combined activity claims only its author's own activities, other than itself, that fit the column, and at most
    // CombinedActivity.MAX_MEMBERS of them. Whether each claim counts is decided when reading.
    val members =
        record.combined
            ?.members
            .orEmpty()
            .filter { it.authority == author.value && it.collection == Nsid.FEED_ACTIVITY && it.rkey != null && it != uri }
            .map { it.value }
            .filter { it.length <= MAX_URI_LENGTH }
            .distinct()
            .take(CombinedActivity.MAX_MEMBERS)
    ActivityMembers.batchInsert(members) { member ->
        this[ActivityMembers.memberUri] = member
        this[ActivityMembers.combinedUri] = uri.value
        this[ActivityMembers.authorDid] = author.value
    }
    replaceActivityGear(uri, author, placement, ActivityGear.SOURCE_RECORD, record.gear)
    replaceBestEfforts(uri, author, placement, ActivityBestEfforts.SOURCE_RECORD, record.bestEfforts)
    // Only an outdoor climb takes ticks (climbing/route-ticks); a details record's are kept and judged by the activity when read.
    val ticks = record.ticks.takeIf { ActivityRecord.takesTicks(record.sport, record.subSport) }
    replaceTicks(uri, author, placement, RouteTicks.SOURCE_RECORD, ticks)
    copyIndexed(uri, author, copyOf, now)
    // Copies of it indexed first, as a rebuild may index them, pair once it's here.
    if (firstIndexed) pairWaitingCopies(uri.value, now = now)
}

/** Records are untrusted: hold the sensors to the lexicon's limits before serving them. */
private fun boundedSensors(sensors: List<ActivitySensor>?): List<ActivitySensor>? =
    sensors
        ?.take(ActivityRecord.MAX_SENSORS)
        ?.map {
            ActivitySensor(
                kind = it.kind.take(MAX_SENSOR_KIND_LENGTH),
                manufacturer = it.manufacturer?.take(MAX_SENSOR_NAME_LENGTH),
                model = it.model?.take(MAX_SENSOR_NAME_LENGTH),
            )
        }
        ?.ifEmpty { null }

/** An origin's copy of a record that holds the indexed row. [record] is null only for a streams row indexed before V15. */
internal class HeldCopy(val origin: String, val visibility: String, val cid: String, val record: String?)

/**
 * Where a copy of an activity, its streams or its zones comes from ([origin]), and the tier it's served at. [snapshot] says the repo was
 * read as a whole (admin/repo-reindex), so nothing tells which of its records came first.
 */
data class Placement(val origin: String, val visibility: String, val snapshot: Boolean = false) {
    companion object {
        val REPO = Placement(Origins.REPO, Visibility.PUBLIC)

        /** [REPO], from a reading of the whole repo. */
        val SNAPSHOT = REPO.copy(snapshot = true)

        fun of(space: SpaceUri) = Placement(space.value, Visibility.known(space.skey))

        /** The placement an [origin] stands for. */
        fun of(origin: String) = if (origin == Origins.REPO) REPO else of(SpaceUri(origin))
    }
}

/** Records are untrusted: hold a dive's lists and gas percents to the lexicon's limits before serving them. */
private fun boundedDive(dive: ActivityDive?): ActivityDive? =
    dive?.copy(
        gases = dive.gases?.take(ActivityDive.MAX_GASES)?.map(::boundedGas),
        tanks = dive.tanks?.take(ActivityDive.MAX_TANKS)?.map(::boundedTank),
        site = dive.site?.take(ActivityDive.MAX_SITE_LENGTH),
        waterType = dive.waterType?.take(MAX_WATER_TYPE_LENGTH),
        recorded = dive.recorded?.let { it.copy(gases = it.gases?.take(ActivityDive.MAX_GASES)?.map(::boundedGas)) },
        // The marks go wherever the dive does, so none names a figure kept narrower.
        typedFigures = boundedMarks(dive.typedFigures) { true },
    )

private fun boundedTank(tank: ActivityDiveTank) =
    tank.copy(
        gas = tank.gas?.let(::boundedGas),
        recorded = tank.recorded?.let { it.copy(gas = it.gas?.let(::boundedGas)) },
        typedFigures = boundedMarks(tank.typedFigures) { true },
    )

private fun boundedGas(gas: ActivityDiveGas) =
    ActivityDiveGas(gas.oxygen.coerceIn(0, ActivityDiveGas.MAX_PERCENT), helium = gas.helium.coerceIn(0, ActivityDiveGas.MAX_PERCENT))

private const val MAX_WATER_TYPE_LENGTH = 64

/**
 * Records are untrusted: keep only photos the lexicon allows, with a real CID, and drop media kinds this AppView can't serve (they stay in
 * the athlete's repo).
 */
internal fun boundedPhotos(media: List<ActivityMedia>?): List<ActivityMedia.Image>? =
    media
        ?.take(ActivityRecord.MAX_MEDIA)
        ?.filterIsInstance<ActivityMedia.Image>()
        ?.filter {
            it.image.mimeType in PHOTO_TYPES &&
                it.image.size in 1..ActivityMedia.Image.MAX_IMAGE_SIZE &&
                ProfileDetailRules.isCid(it.image.ref.link)
        }
        ?.map { photo ->
            photo.copy(
                alt = photo.alt?.take(ActivityMedia.Image.MAX_ALT_LENGTH),
                aspectRatio = photo.aspectRatio?.takeIf { it.width > 0 && it.height > 0 },
            )
        }
        ?.ifEmpty { null }

private val PHOTO_TYPES = setOf("image/webp", "image/jpeg")

// Records are untrusted, so free text is clamped to the lexicon maxLength (or the column size) before it's stored.
/** The most of a record's `sport` and `subSport` the index and views keep: the column size. */
internal const val MAX_SPORT_LENGTH = 64

/** The lexicon `maxLength` of an activity's `device`, which `#recordingView` and `#memberView` hold to as well. */
internal const val MAX_DEVICE_LENGTH = 256
internal const val MAX_URI_LENGTH = 512
private const val MAX_SENSOR_KIND_LENGTH = 64
private const val MAX_SENSOR_NAME_LENGTH = 128

/**
 * Records are untrusted: hold the marks of figures typed by hand (feed/figure-corrections) to the lexicon's limits, and drop those naming a
 * figure the same record doesn't hold ([holds]), so a wider record can't say one was typed that is kept narrower. A name this AppView
 * doesn't know stays.
 */
internal fun boundedMarks(marks: List<String>?, holds: (figure: String) -> Boolean): List<String>? =
    marks
        ?.asSequence()
        ?.filter { it.length <= MAX_MARK_LENGTH && (it !in TypedFigure.all || holds(it)) }
        ?.distinct()
        ?.take(MAX_MARKS)
        ?.toList()
        ?.ifEmpty { null }

private const val MAX_MARK_LENGTH = 64
private const val MAX_MARKS = 32

/** A feed card preview list (feed/feed-cards) from an untrusted record: at most the lexicon's length, nothing negative. */
internal fun boundedPreview(values: List<Long>?): List<Long>? = values?.take(ActivityRecord.MAX_PREVIEW)?.map { it.coerceAtLeast(0) }

/**
 * Whether the activity at [uri] is indexed at any tier. Deliberately not filtered by
 * [io.github.solcott.activitytracker.appview.api.visibleTo]: the indexer asks whether a copy exists, never what anyone may see.
 */
internal fun JdbcTransaction.activityIndexed(uri: String): Boolean =
    !Activities.select(Activities.uri).where { Activities.uri eq uri }.limit(1).empty()
