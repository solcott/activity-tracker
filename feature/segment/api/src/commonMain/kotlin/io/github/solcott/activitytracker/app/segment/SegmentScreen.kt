package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.names.PlaceNameFields
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.isRanked
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.uistate.ContentState
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The segment at [uri] (segments/segment-efforts): its line, name, length and sport group, and the viewer's own efforts on it. [board] is
 * the board type (a `SegmentBoard` value) its Mayor card and boards open on: the type of the activity it was opened from, or null for the
 * AppView's default.
 */
@CircuitSerializable(SessionScope::class) data class SegmentScreen(val uri: String, val board: String? = null) : Screen

/**
 * A segment shared with someone who isn't signed in (segments/signed-out-segment-pages): the same [SegmentState] as [SegmentScreen], read
 * without an account, with no Mayor and no place of the viewer's. Only the web's signed-out shell opens it.
 */
@CircuitSerializable(AppScope::class) data class SharedSegmentScreen(val uri: String) : Screen

@Immutable
data class SegmentState(
    /** The segment, with whether it's loading or failed to; null until it first loads. */
    val content: ContentState<SegmentView?> = ContentState(null),
    /** The segment's line at precision 5, as the maps draw activity routes; null until loaded. */
    val polyline: String? = null,
    /** The viewer's own efforts on it, fastest first; empty while loading, when they have none, or when they failed to load. */
    val efforts: ImmutableList<EffortView> = persistentListOf(),
    /**
     * Whether the viewer starred it (segments/segment-favorites); null while unknown (not yet read, unreadable, or this session can't use
     * stars), when the star isn't offered.
     */
    val starred: Boolean? = null,
    /** Credit for the data the segment's line came from; null for an athlete's segment, or until loaded. */
    val credit: SegmentCredit? = null,
    /**
     * The segment's Mayor for the last 90 days and the viewer's own count (segments/segment-mayors); null when not shown: the segment isn't
     * active, or the board hasn't loaded or failed to.
     */
    val mayor: MayorSummary? = null,
    /**
     * The segment's all-time leaderboard in brief (segments/segment-leaderboards): its fastest entry and the viewer's own; null when not
     * read yet, when it failed, or when [offersLeaderboard] is false. The card shows whenever [offersLeaderboard], with or without it.
     */
    val leaderboard: LeaderboardSummary? = null,
    /** The trails and roads the segment lies on, by name, for the heading's "on" line (segments/segment-page); empty when none loaded. */
    val trails: ImmutableList<SegmentTrail> = persistentListOf(),
    /** The segment's names (segments/segment-names): the sheet, a deletion being confirmed, the last failure, and their events. */
    val names: PlaceNameFields = PlaceNameFields(),
    /** The segment's terrain profile (segments/segment-elevation); null when the AppView sent none, or until loaded. */
    val profile: SegmentProfile? = null,
    /**
     * The choice of its segment group's sport groups and directions (segments/segment-groups); null until loaded, and shown only while
     * [GroupSwitcher.offered].
     */
    val group: GroupSwitcher? = null,
    /**
     * The segment the page is showing or loading: the screen's, or another of its segment group chosen on the page; null before it's known.
     */
    val shown: AtUri? = null,
    /** Keeping its trail details true (segments/trail-detail-suggestions): the sheet, the picker, the quick check and their events. */
    val trail: TrailFields = TrailFields(),
    /** What the segment is like now (segments/trail-reports): the Conditions card, the report sheet, adding photos and their events. */
    val reports: ReportFields = ReportFields(),
    /**
     * The end of the efforts part (goals/goal-marks): the athlete's time goal here, or Set a time goal; null on a lift, before the segment
     * loads, or while their goals can't be read.
     */
    val timeGoal: SegmentTimeGoal? = null,
    /**
     * What's along the segment in its direction (places/amenities): the Along the way card after the profile and before Trail details, and
     * the map's amenity marks, whose camera follows [AmenityList.focus]. Null with none, and while they load or when they failed. The
     * sheet's lead card is unchanged by it.
     */
    val amenities: AmenityList? = null,
    /**
     * The race organizer's line under the name, between the land manager's and the steward's (segments/trail-updates): "Closed for a race
     * until 2:00 PM, per Wasatch Trail Series", worded at the presenter's clock; null when no course grant counts here now.
     */
    val raceOrganizer: StewardLine? = null,
    /**
     * A river segment's rapids in its direction (segments/segment-page): the Rapids card after the profile and before Along the way, and
     * the map's class marks, sharing [amenities]' selection. Null with none.
     */
    val rapids: AmenityList? = null,
    /** The segment's link Share hands on (ui/share-link), for every viewer; null until it loads, or when the build has no link host. */
    val shareLink: String? = null,
    /**
     * Set when the page is shared with someone who isn't signed in (segments/signed-out-segment-pages), naming the segment for its sign-in
     * card: no star, goal, efforts, Mayor, own place or report controls. Null for a signed-in viewer.
     */
    val signedOut: SignedOutViewer? = null,
    val eventSink: (SegmentEvent) -> Unit = {},
) : CircuitUiState {
    /** The boards row shows the Mayor card: never on a segment shared signed out, which has no Mayor to show (design decision 5). */
    val showsMayor: Boolean
        get() = signedOut == null

    /** The Leaderboard card says the viewer's own place: never on a segment shared signed out, which has no viewer. */
    val showsOwnPlace: Boolean
        get() = signedOut == null

    /** [content]'s segment: the last loaded, or null before the first. */
    val segment: SegmentView?
        get() = content.data

    /** Every amenity mark the map draws: the rapids' numerals and what's along the way, sharing one selection. */
    val amenityMarks: ImmutableList<AmenityMark>
        get() = (rapids?.marks.orEmpty() + amenities?.marks.orEmpty()).toImmutableList()

    /** Where the map moves to frame the selected mark, whichever card holds it: the cards share one request. */
    val amenityFocus: MapCameraRequest?
        get() = rapids?.focus ?: amenities?.focus

    /** A tap on the map's mark [id]: opens its row in the Rapids card or Along the way, whichever holds it. */
    fun selectMark(id: String) {
        val list = listOfNotNull(rapids, amenities).firstOrNull { list -> list.rows.any { it.id == id } } ?: return
        list.eventSink(list.markEvent(id))
    }

    /** Whether the map draws downstream chevrons along the line: a one-way paddle segment's (segments/segment-direction). */
    val downstream: Boolean
        get() = segment?.let { it.oneWay == true && it.record.sport == SegmentSportGroup.PADDLE } == true

    /** "Looked after by Draper Trail Alliance" under the name, for a stewarded segment (segments/trail-updates); null for none. */
    val steward: StewardLine?
        get() = segment?.stewardship?.let(TrailStewardTexts::line)

    /** "Managed by Salt Lake County" under the name, for a trail within a land manager's jurisdiction (clubs/organization-accounts). */
    val landManager: StewardLine?
        get() = segment?.landManager?.let(TrailStewardTexts::landManagerLine)

    /** The lines under the sign, in order: the land manager, the race organizer, then the steward (segments/trail-updates). */
    val stewardLines: ImmutableList<StewardLine>
        get() = listOfNotNull(landManager, raceOrganizer, steward).toImmutableList()

    /**
     * Whether a refresh shows its progress row: not while another segment of the segment group chosen on the page loads over the last one
     * (segments/segment-groups), so the page keeps its place.
     */
    val showsRefreshProgress: Boolean
        get() = segment?.let { shown == null || it.uri == shown } ?: true

    /** The segment's original name (its record's) when a community name replaced it, else null. */
    val originalName: String?
        get() = segment?.let { it.record.name.takeIf { original -> original != it.currentName } }

    /** Propose a name is offered: the AppView says the viewer may propose now. */
    val canPropose: Boolean
        get() = segment?.viewer?.canProposeName == true

    /** The viewer may vote ([SegmentView.viewer]'s flag); [PlaceNameFields.canVoteHere] says whether this session can send it. */
    val canVote: Boolean
        get() = segment?.viewer?.canVoteOnNames == true

    /** The segment's line as a route map, its start and end marked; null until loaded or for a line too short to draw. */
    val routeMap: RouteMap?
        get() = polyline?.let { RouteMap.of(it) }

    /** [profile] as a chart in [units], as both UIs draw it; null without a profile. */
    fun chart(units: UnitSystem): LineChart? = profile?.chart(units)

    /**
     * The Trail details rows (segments/trail-attributes): the served `trail`, with only the difficulty scales that fit the segment's sport
     * group; empty when the AppView sent none, so the section is left out.
     */
    fun trailDetails(): List<TrailDetail> = TrailTexts.rows(segment?.trail, segment?.record?.sport)

    /**
     * [trailDetails] in their cards (segments/trail-attributes), each row with its source and notes, opening its sheet for a rider, and
     * each detail with only open suggestions as a question row (segments/trail-detail-suggestions); empty when there's nothing to show.
     */
    fun trailGroups(): List<TrailDetailGroup> =
        TrailContributionTexts.groups(segment, rider = segment?.viewer?.canVoteOnTrailDetails == true && trail.canVoteHere)

    /** The details' heading: "Section details" on a river (paddle) segment, else "Trail details". */
    val trailTitle: AppText
        get() = TrailTexts.title(river = segment?.record?.sport == SegmentSportGroup.PADDLE)

    /** "Riders confirmed these in Nov 2026", over the cards; null when no detail was confirmed by enough riders. */
    val trailLastConfirmed: AppText?
        get() = TrailContributionTexts.lastConfirmed(segment)

    /** Whether the empty segment's invitation shows in place of the cards: a regular, and no details or suggestions at all. */
    val invitesTrailDetails: Boolean
        get() = segment?.let { it.trail == null && it.trailSuggestions.isEmpty() && trail.missing.isNotEmpty() } == true

    /** Whether "Add a missing detail" shows under the cards: a regular, and the segment already has some details. */
    val offersMissingDetail: Boolean
        get() = trail.missing.isNotEmpty() && !invitesTrailDetails

    /** The figure row in [units] (segments/segment-page); empty before the segment loads. */
    fun figures(units: UnitSystem): List<SignFigure> = segment?.let { SegmentPageTexts.figures(it, profile, units) }.orEmpty()

    /**
     * The segment's sign in [units] (segments/segment-page, ui/card-pages): its look by its surface (a whitewater section's water sign with
     * its class tile for a river segment), its kicker, name and status, its rating's shape, and its figure row; null before it loads.
     */
    fun sign(units: UnitSystem): PlaceSign? = segment?.let { s ->
        val river = s.record.sport == SegmentSportGroup.PADDLE
        PlaceSign(
            look = s.track?.let { TrackTexts.look(it, s.trail) } ?: PlaceSignLook.of(s.trail, road = false, river = river),
            riverClass = if (river) RiverTexts.signClass(s.trail) else null,
            kicker = SegmentPageTexts.signKicker(s),
            name = s.currentName,
            status = PlaceSign.statusMark(s.status),
            ratings = listOfNotNull(TrailRating.of(s)).map(::SignRating).toImmutableList(),
            // A lap track's tile already says its lap, so the figure row doesn't repeat it (segments/lap-tracks).
            figures =
                figures(units).filter { s.track == null || it.label != TrackTexts.lapFigure }.take(PlaceSign.MAX_FIGURES).toImmutableList(),
            original = originalName?.let(PlaceNameTexts::originally),
            lap = s.track?.let { TrackTexts.lap(s.distanceMeters, units) },
        )
    }

    /** [trails] as a plain list, a copy, for Swift. */
    val shownTrails: List<SegmentTrail>
        get() = trails.toList()

    /**
     * Whether the boards row shows: an active segment whose efforts are ranked ([ranksEfforts]: not a lift, snowmobile segment or sled
     * run), which always has its Leaderboard card; shared signed out, only once its board has a leader, since no place of the viewer's
     * could fill it.
     */
    val showsBoards: Boolean
        get() = offersLeaderboard && (signedOut == null || leaderboard?.leader != null)

    /** A lift is matched but never ranked or renamed (segments/segment-lifts): no leaderboard, Mayor or names. */
    val isLift: Boolean
        get() = segment?.let { SegmentKind.of(it.record.kind) == SegmentKind.LIFT } == true

    /** A lap track (segments/lap-tracks): ranked or not, the AppView says ([TrackView.ranked]); never renamed or given a time goal. */
    val track: TrackView?
        get() = segment?.track

    /** The Leaderboard card's title: "Best laps" on a ranked track, else Leaderboard. */
    val leaderboardTitle: AppText
        get() = SegmentPageTexts.leaderboardTitle(segment)

    /** The Leaderboard button shows: an active segment whose efforts are ranked. */
    val offersLeaderboard: Boolean
        get() = segment?.let { it.ranksEfforts && SegmentStatus.of(it.status) == SegmentStatus.ACTIVE } == true

    /**
     * Whether the efforts part shows: on every segment but a sled run, which no activity type matches yet (segments/segment-page), and
     * never shared signed out, with no efforts of the viewer's.
     */
    val showsEfforts: Boolean
        get() = signedOut == null && segment?.record?.sport != SegmentSportGroup.SLED

    /**
     * The efforts part's heading: Your sessions on an unranked track (segments/lap-tracks), Your rides on a lift or a snowmobile segment,
     * else Your efforts.
     */
    val effortsHeading: AppText
        get() =
            if (track?.ranked == false) TrackTexts.yourSessions
            else SegmentPageTexts.efforts(lift = isLift || segment?.record?.sport == SegmentSportGroup.SNOWMOBILE)

    /**
     * What ends the efforts part on a segment whose efforts are never ranked, in [units]: an unranked track's line ("Circuit laps aren't
     * ranked.", or the short-track line with the ranked length), or its sport group's ("Snowmobile rides aren't ranked.").
     */
    fun unrankedNote(units: UnitSystem): AppText? =
        track?.let { TrackTexts.unranked(it, units) } ?: segment?.record?.sport?.let(SegmentPageTexts::unranked)

    /** Whether the efforts part ends with an [unrankedNote], which says enough alone when there are no efforts. */
    val endsUnranked: Boolean
        get() = unrankedNote(UnitSystem.Metric) != null

    /** Whether the efforts part says the viewer has none: no efforts and no [unrankedNote], which says enough alone. */
    val saysNoEfforts: Boolean
        get() = efforts.isEmpty() && !endsUnranked
}

/**
 * Whether this segment's efforts are ranked, with boards, ranks and time goals (segments/segment-leaderboards): not a lift, not a
 * snowmobile segment, whose rides are listed but never ranked, and not a sled run, which no activity type matches yet.
 */
val SegmentView.ranksEfforts: Boolean
    get() = SegmentSportGroup.isRanked(record.sport, record.kind, track) && record.sport != SegmentSportGroup.SLED

/**
 * A segment's terrain profile as the screen draws it (segments/segment-elevation): [heightsM] in meters, evenly spaced along its
 * [distanceMeters] from start to end, and each point's grade in percent over about 50 m, [gradesPercent], positive uphill.
 */
@Immutable
data class SegmentProfile(
    val heightsM: ImmutableList<Double>,
    val distanceMeters: Long,
    val gradesPercent: ImmutableList<Double>,
    /** The steepest absolute grade along the line, in percent, as the AppView measured it; null when it sent none. */
    val maxGradePercent: Double? = null,
) {
    /** How far apart the heights are, in meters. */
    val spacingMeters: Double
        get() = if (heightsM.size > 1) distanceMeters.toDouble() / (heightsM.size - 1) else 0.0

    /** The highest of [heightsM], in meters. */
    val highM: Double
        get() = heightsM.maxOrNull() ?: 0.0

    /** The lowest of [heightsM], in meters. */
    val lowM: Double
        get() = heightsM.minOrNull() ?: 0.0

    /** Each point's [GradeBand]. */
    val gradeBands: List<Int>
        get() = gradesPercent.map(GradeBand::of)
}

/** The five bands a profile is tinted by, from a point's absolute grade in percent: under 3, 3 to 6, 6 to 10, 10 to 15, and 15 or more. */
object GradeBand {
    /** Each band's lowest grade in percent, after the first. */
    val THRESHOLDS: ImmutableList<Double> = persistentListOf(3.0, 6.0, 10.0, 15.0)

    /** How many bands there are. */
    const val COUNT = 5

    /** The band of [gradePercent], whichever way the slope goes. */
    fun of(gradePercent: Double): Int = THRESHOLDS.count { abs(gradePercent) >= it }
}

/** An active segment's leaderboard in brief: its fastest entry, null when no one is on it, and the [viewer]'s own entry when on it. */
@Immutable data class LeaderboardSummary(val leader: LeaderboardEntry?, val viewer: LeaderboardEntry?)

/** A trail or road a segment lies on: its [uri], which opens its Trail page, and its [name]. */
@Immutable data class SegmentTrail(val uri: AtUri, val name: String)

/** An active segment's Mayors board in brief: its [leader], null when it has no Mayor yet, and the [viewer]'s own entry when on it. */
@Immutable data class MayorSummary(val leader: MayorEntry?, val viewer: MayorEntry?)

/**
 * Credit for the data a segment's line came from, by its record's `source` (segments/segment-records). Every screen that draws a segment's
 * line shows it: an OpenStreetMap line may be shown only with OSM's attribution.
 */
@Immutable
sealed interface SegmentCredit {
    /** `osm`: "© OpenStreetMap contributors", linking to OSM's copyright page, with the data's [license]. */
    data class OpenStreetMap(val license: String) : SegmentCredit

    /** `agency`: trail data from the agency [attribution] names, or public agency trail data when it names none, under [license]. */
    data class Agency(val license: String, val attribution: String? = null) : SegmentCredit

    /** Any other source: only its licence [id], since the source is free text any client writes. */
    data class License(val id: String) : SegmentCredit
}

/** The segment page's time goal row: [line] opening the goal at [goalUri], or Set a time goal while [goalUri] is null. */
@Immutable data class SegmentTimeGoal(val goalUri: String?, val line: AppText)

sealed interface SegmentEvent {
    data object Back : SegmentEvent

    /** The sign-in card on a segment shared signed out: the front page, saying [reason], on Create an account when [createAccount]. */
    data class AskSignIn(val reason: SignInReason, val createAccount: Boolean = false) : SegmentEvent

    /** Opens the athlete's time goal here, or the new goal form preset to a time on this segment ([SegmentState.timeGoal]). */
    data object TimeGoal : SegmentEvent

    /** Loads the segment again after it failed to load ([SegmentState.content]). */
    data object Retry : SegmentEvent

    /** Stars the segment, or unstars it when [SegmentState.starred]. */
    data object ToggleStar : SegmentEvent

    /** Opens the segment's line full screen (segments/segment-map-viewer). */
    data object OpenMap : SegmentEvent

    /** Opens the activity an effort came from. */
    data class OpenActivity(val uri: AtUri) : SegmentEvent

    /** Opens the earlier segment a duplicate duplicates. */
    data object OpenOriginal : SegmentEvent

    /** Opens the segment's leaderboard; offered only for an active segment. */
    data object OpenLeaderboard : SegmentEvent

    /** Opens the segment's Mayors board (segments/segment-mayors); offered only for an active segment. */
    data object OpenMayors : SegmentEvent

    /** Opens the Trail page of [uri], a trail or road the segment lies on. */
    data class OpenTrail(val uri: AtUri) : SegmentEvent

    /** Shows [uri], another segment of its segment group (segments/segment-groups), on the same page; back still leaves the page. */
    data class SwitchGroup(val uri: AtUri) : SegmentEvent

    /** Opens the club [did] that looks after it, from the steward line (segments/trail-updates). */
    data class OpenClub(val did: String) : SegmentEvent

    /** Opens the work day [uri] (a club event's AT-URI), from the Conditions card's Help out. */
    data class OpenWorkday(val uri: String) : SegmentEvent
}
