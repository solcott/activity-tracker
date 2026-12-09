// Builders take every field a test may change, each with a default, so a test names only what it cares about.
@file:Suppress("LongParameterList")

package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.data.units.UnitFactors.MM_PER_M
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.GroupPartner
import io.github.solcott.activitytracker.lexicon.app.LatestActivity
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.SharedFrom
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Instant

fun fakeProfileBasic(
    did: Did = Fixed.ALICE,
    handle: String = handleOf(did),
    displayName: String? = displayNameOf(did),
    avatar: String? = null,
    sports: List<String>? = null,
    viewer: ProfileViewerState? = null,
    latestActivity: LatestActivity? = null,
): ProfileViewBasic =
    ProfileViewBasic(
        did = did,
        handle = Handle(handle),
        displayName = displayName,
        avatar = avatar,
        sports = sports,
        viewer = viewer,
        latestActivity = latestActivity,
    )

fun fakeProfile(
    did: Did = Fixed.ALICE,
    handle: String = handleOf(did),
    displayName: String? = displayNameOf(did),
    description: String? = "Trail runner and weekend rider.",
    avatar: String? = null,
    details: ProfileDetails? = ProfileDetails(location = Location(locality = "Boulder", region = "CO", country = "US")),
    activitiesCount: Long = 42,
    followersCount: Long = 12,
    followsCount: Long = 8,
    followPolicy: String? = null,
): ProfileView =
    ProfileView(
        did = did,
        handle = Handle(handle),
        displayName = displayName,
        description = description,
        avatar = avatar,
        details = details,
        followPolicy = followPolicy,
        activitiesCount = activitiesCount,
        followersCount = followersCount,
        followsCount = followsCount,
    )

fun fakeActivityRecord(
    sport: String = Sport.RIDE,
    title: String? = "Morning Ride",
    startedAt: Instant = Fixed.STARTED_AT,
    elapsedTime: Long = 3_900,
    movingTime: Long? = 3_600,
    distance: Long? = 32_400,
    elevationGain: Long? = 410,
    polyline: String? = Fixed.POLYLINE,
    description: String? = null,
    utcOffset: Int? = MDT_OFFSET_MINUTES,
    device: String? = null,
): ActivityRecord =
    ActivityRecord(
        sport = sport,
        startedAt = startedAt,
        elapsedTime = elapsedTime,
        createdAt = Fixed.CREATED_AT,
        title = title,
        description = description,
        movingTime = movingTime,
        distance = distance,
        elevationGain = elevationGain,
        avgSpeed = distance?.let { d -> movingTime?.let { t -> d * MM_PER_M / t } },
        polyline = polyline,
        utcOffset = utcOffset,
        device = device,
    )

fun fakeActivity(
    rkey: String = "3kactivity1",
    author: ProfileViewBasic = fakeProfileBasic(),
    record: ActivityRecord = fakeActivityRecord(),
    likeCount: Long = 3,
    commentCount: Long = 1,
    visibility: String? = Visibility.PUBLIC,
): ActivityView =
    ActivityView(
        uri = Fixed.uri(author.did, Nsid.FEED_ACTIVITY, rkey),
        cid = Fixed.cid(rkey),
        author = author,
        record = record,
        likeCount = likeCount,
        commentCount = commentCount,
        indexedAt = Fixed.CREATED_AT,
        visibility = visibility,
    )

/**
 * [author]'s activity shared through for-my.space by another app (feed/formy-activities), as the AppView serves it: a
 * `space.for-my.activity` URI, no likes or comments, and the app it came from, [app] (null for one the AppView couldn't name), given only
 * by day when [dateOnly].
 */
private const val DAY_SECONDS = 86_400L

fun fakeSharedActivity(
    rkey: String = "3kshared1",
    author: ProfileViewBasic = fakeProfileBasic(),
    app: String? = "Treeline",
    dateOnly: Boolean = false,
): ActivityView =
    ActivityView(
        uri = Fixed.uri(author.did, Nsid.FORMY_ACTIVITY, rkey),
        cid = Fixed.cid(rkey),
        author = author,
        record =
            fakeActivityRecord(
                sport = Sport.RUN,
                title = "Lunch run",
                // A day-only record starts at its day's start in UTC, with no offset.
                startedAt =
                    if (dateOnly) Instant.fromEpochSeconds(Fixed.STARTED_AT.epochSeconds.floorDiv(DAY_SECONDS) * DAY_SECONDS)
                    else Fixed.STARTED_AT,
                utcOffset = if (dateOnly) null else MDT_OFFSET_MINUTES,
            ),
        likeCount = 0,
        commentCount = 0,
        indexedAt = Fixed.CREATED_AT,
        visibility = Visibility.PUBLIC,
        sharedFrom =
            SharedFrom(
                clientId = app?.let { "https://treeline.example/oauth/client-metadata.json" },
                name = app,
                url = app?.let { "https://treeline.example/activities/$rkey" },
                dateOnly = dateOnly.takeIf { it },
            ),
    )

/** [author]'s activity [rkey], done together with another's (feed/group-activities). */
fun fakeGroupPartner(author: ProfileViewBasic = fakeProfileBasic(Fixed.CAROL), rkey: String = "3kpartner1"): GroupPartner =
    GroupPartner(author = author, uri = Fixed.uri(author.did, Nsid.FEED_ACTIVITY, rkey))

fun fakeComment(
    rkey: String = "3kcomment1",
    author: ProfileViewBasic = fakeProfileBasic(Fixed.BOB),
    text: String = "Great ride!",
    createdAt: Instant = Fixed.CREATED_AT,
): CommentView =
    CommentView(
        uri = Fixed.uri(author.did, Nsid.FEED_COMMENT, rkey),
        cid = Fixed.cid(rkey),
        author = author,
        text = text,
        createdAt = createdAt,
    )

fun fakeGearItem(
    name: String = "Gravel bike",
    type: String = GearType.BIKE,
    brand: String? = "Rivendell",
    model: String? = "Appaloosa",
    sports: List<String>? = listOf(Sport.RIDE),
    weight: Int? = 11_200,
): GearItemRecord =
    GearItemRecord(name = name, type = type, createdAt = Fixed.CREATED_AT, brand = brand, model = model, sports = sports, weight = weight)

private fun handleOf(did: Did): String = "${did.value.substringAfterLast(':')}.test"

private fun displayNameOf(did: Did): String = did.value.substringAfterLast(':').replaceFirstChar { it.uppercase() }

/** Mountain Daylight Time, where the sample route is. */
private const val MDT_OFFSET_MINUTES = -6 * 60
