package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.activitylist.ActivityCardContent
import io.github.solcott.activitytracker.app.icon.SportIconNames
import io.github.solcott.activitytracker.app.segment.EffortTexts
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.GoalMetText
import io.github.solcott.activitytracker.app.text.HighlightTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.app.text.TypedFigureTexts
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * What a [LogbookStory] item names: the venue it was at, its PRs over distances, a new hardest send, the segment PRs, its top 3 leaderboard
 * places, its first visits to summits and passes, the segments ridden, who it was done with, or a goal it met.
 */
enum class LogbookStoryKind {
    Venue,
    DistancePrs,
    HardestSend,
    Prs,
    Places,
    FirstVisits,
    Segments,
    With,
    GoalMet,
}

/**
 * An item of the activity header's story line (feed/activity-page-layout): its [kind], its [text] ("2 segment PRs") and the [jump] key of
 * the page's item it scrolls to ([PageJump.SEGMENTS], [PageJump.ROUTES], [PageJump.SITES], [PageJump.GROUP]), or none for an item that only
 * says something (a PR over a distance, a met goal, the venue). A venue's item draws its steel swatch with [venueGlyph], its lead
 * facility's. A class so Swift can read a list of them.
 */
@Immutable class LogbookStory(val kind: LogbookStoryKind, val text: AppText, val jump: String?, val venueGlyph: VenueGlyph? = null)

/**
 * The activity page's header (feed/activity-page-layout, DESIGN.md "Activity header"), chosen once for both UIs: the title (the page's
 * heading) after the sport's icon, the author with the start and the device, the visibility (a `Visibility` token), the hero figures and
 * the story.
 *
 * @property sportIcon the sport's icon, by its image's name ([SportIconNames]).
 * @property sport what the icon is read as ("Ride").
 * @property line when and with what, under the author ("Yesterday at 7:12 AM · Garmin Edge 840"): what of them the viewer may see and the
 *   record names; null for neither.
 * @property startMark the start's visibility on the owner's page when its category is narrower than the activity; null otherwise.
 */
@Immutable
@Suppress("LongParameterList") // One value per line of the header, which both UIs read by name.
class ActivityLogbook(
    val sportIcon: String,
    val sport: AppText,
    val line: AppText?,
    val startMark: String?,
    val visibility: String,
    val title: AppText,
    val author: AppText,
    val authorDid: Did,
    val figures: ImmutableList<Figure>,
    val story: ImmutableList<LogbookStory>,
    private val record: ActivityRecord,
    private val zone: TimeZone,
    private val lengthsEdited: Boolean = false,
) {
    /**
     * Under the figures, that the athlete edited the time (feed/time-correction) and which figures they edited or added by hand, in [units]
     * (feed/figure-corrections); null for none.
     */
    fun typedFigures(units: UnitSystem): AppText? = TypedFigureTexts.line(record, units, zone, lengthsEdited)

    /** Whether the header has a story line. */
    val hasStory: Boolean
        get() = story.isNotEmpty()
}

/** The activity header's lines, chosen from the page. */
object LogbookTexts {
    /** [page]'s header, its start read beside [now] in [zone]. */
    fun of(page: ActivityDetailPage, now: Instant, zone: TimeZone): ActivityLogbook {
        val activity = page.activity
        val record = activity.record
        val start = page.page.start
        val startText = (start?.value as? FigureValue.StartTime)?.let { StartText.of(it, now, zone) }
        return ActivityLogbook(
            sportIcon = SportIconNames.of(record.activityType),
            sport = LabelText.activityType(record.activityType),
            line = AppText.dotted(listOfNotNull(startText, record.device?.let(AppText::written))),
            startMark = start?.mark,
            visibility = activity.visibilityOrPublic,
            title = ActivityPageTexts.heading(activity),
            author = LabelText.name(activity.author),
            authorDid = activity.author.did,
            figures = page.page.hero,
            story = story(page),
            record = activity.effectiveRecord(),
            zone = zone,
            lengthsEdited = page.charts?.let { it.lengthsEdited || (it.lengths.isNotEmpty() && record.recordedPoolLength != null) } == true,
        )
    }

    /**
     * The story line: its PRs over distances ("5 km PR in 21:40"), a new hardest send, the segment PRs it holds ("2 segment PRs"), its top
     * 3 leaderboard places ("2nd on Rattler", or "2 top 3 places"), its first visits ("First time on Mount Olympus"), the segments it has
     * efforts on ("4 segments"), and who it was with as the feed card says ("with Bob", "with Bob and 2 others"), then each goal it met
     * ("Weekly distance goal met", goals/goal-met-marks); each left out with nothing to name.
     */
    fun story(page: ActivityDetailPage): ImmutableList<LogbookStory> {
        val efforts = page.segments.flatMap { group -> group.rows.map { it.effort } }
        val prs = efforts.count(EffortTexts::isPr)
        val segments = efforts.map { it.segment.uri }.distinct().size
        return buildList {
            // The venue an indoor session was at, first, only where the viewer may see the visit (sites/venues).
            page.activity.site
                ?.takeIf { it.kind == SiteKind.VENUE }
                ?.let { add(LogbookStory(LogbookStoryKind.Venue, AppText.written(it.name), null, VenueTexts.leadGlyph(it.venue))) }
            val highlights = page.activity.highlights
            HighlightTexts.distancePrs(highlights)?.let { add(LogbookStory(LogbookStoryKind.DistancePrs, it, jump = null)) }
            HighlightTexts.hardestSend(highlights)?.let { add(LogbookStory(LogbookStoryKind.HardestSend, it, PageJump.ROUTES)) }
            if (prs > 0) add(LogbookStory(LogbookStoryKind.Prs, AppText.count("logbook_segment_prs", prs), PageJump.SEGMENTS))
            places(efforts)?.let { add(LogbookStory(LogbookStoryKind.Places, it, PageJump.SEGMENTS)) }
            HighlightTexts.firstVisits(highlights)?.let { add(LogbookStory(LogbookStoryKind.FirstVisits, it, PageJump.SITES)) }
            if (segments > 0) {
                add(LogbookStory(LogbookStoryKind.Segments, AppText.count("logbook_segments", segments), PageJump.SEGMENTS))
            }
            ActivityCardContent.togetherWith(page.partners)?.let { add(LogbookStory(LogbookStoryKind.With, it, PageJump.GROUP)) }
            page.activity.goalsMet.orEmpty().forEach { add(LogbookStory(LogbookStoryKind.GoalMet, GoalMetText.of(it), jump = null)) }
        }
            .toImmutableList()
    }

    /** The top 3 leaderboard places among [efforts]: "2nd on Rattler" for one, "2 top 3 places" for more; null for none. */
    private fun places(efforts: List<EffortView>): AppText? {
        val places = efforts.filter(EffortTexts::onPodium)
        val only = places.singleOrNull() ?: return AppText.countOrNull("logbook_places", places.size)
        return EffortTexts.rank(only)?.let { AppText.named("logbook_place", it, AppText.written(only.segment.name)) }
    }

    /** The section bar's place of the [index]th of [count] sections: "Section 2 of 9". */
    fun place(index: Int, count: Int): AppText = AppText.named("section_place", AppText.whole(index + 1), AppText.whole(count))

    /** The section bar's button, opening the menu of the page's sections. */
    val sections: AppText = AppText.named("section_menu")
}
