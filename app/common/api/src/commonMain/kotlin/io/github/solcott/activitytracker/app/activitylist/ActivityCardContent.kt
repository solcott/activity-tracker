package io.github.solcott.activitytracker.app.activitylist

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.RouteShape
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.MediaMosaic
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.media.mediaItems
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.moderation.NoticeText
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.CardStatsText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.GoalMetText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.app.ui.narrowerCategories
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.WarnReason
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.GroupPartner
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * What opens an activity card (feed/feed-cards): its [Mosaic] of route and photos, its preview [Chart] on a tonal tile when it has neither,
 * or [None], when the card opens with its author line.
 */
enum class ActivityCardHead {
    Mosaic,
    Chart,
    None,
}

/**
 * One count in an action row: the number beside its icon ("3") and what a screen reader says for it ("3 likes"). A count of zero has none
 * ([of] gives null), so its icon stands alone (DESIGN.md "Action row").
 */
@Immutable
data class CardCount(val value: AppText, val spoken: AppText) {
    companion object {
        /** [count] under the plural [name] ("like_count"), or null at zero. */
        fun of(count: Long, name: String): CardCount? = if (count > 0) CardCount(AppText.whole(count), AppText.count(name, count)) else null
    }
}

/** A detail category's lock on the owner's card: its line ("Heart rate · Only me") and what a screen reader says for it. */
@Immutable data class LockLine(val text: AppText, val spoken: AppText)

/**
 * What one activity card shows of [activity] for a viewer who is its author ([isOwn]) or not, chosen once for the shared and the native
 * card (dev/shared-display-text): who and when, the labels' notices and blur, the title, the figures, the owner's locks, the media and
 * route, and whether Like is offered and given. Each UI only lays it out.
 */
@Immutable
@Suppress("TooManyFunctions") // One per line of the card, so both UIs ask the same.
class ActivityCardContent(val activity: ActivityView, val isOwn: Boolean) {
    /** Every detail the viewer was served, with what they weren't left out. */
    val record: ActivityRecord = activity.effectiveRecord()

    /** The type its icon and untitled title show. */
    val type: ActivityType = record.activityType

    /** How its labels and its author's treat it (`moderation/labels`). */
    val decision: ModerationDecision = ModerationDecision.of(activity.labels, activity.author.labels, isOwn)

    /** The media label its photos are blurred under until revealed, if any. */
    val blur: BlurReason? = ModerationDecision.mediaOf(activity.labels, activity.author.labels)

    /** The media label the author's avatar is blurred under, from their account alone (the card's own labels blur only its media). */
    val avatarBlur: BlurReason? = ModerationDecision.mediaOf(null, activity.author.labels)

    /** The warning its labels or its author's carry, whatever else applies. */
    val warn: WarnReason? = ModerationDecision.warnOf(activity.labels, activity.author.labels)

    /** The owner's own taken-down activity: its photos are placeholders, since the AppView no longer serves them. */
    val takenDown: Boolean
        get() = decision == ModerationDecision.Takedown

    /**
     * Whether it's another app's shared activity (feed/formy-activities): it has no likes, comments, segments, gear or group here, and
     * names the app it came from ([sharedFrom]).
     */
    val shared: Boolean
        get() = activity.sharedFrom != null

    /** Like is offered on others' activities only, never on a shared one. */
    val offersLike: Boolean
        get() = !isOwn && !shared

    /** Whether the action row shows its likes and comments: a shared activity has neither. */
    val offersComments: Boolean
        get() = !shared

    /** The app a shared activity came from, "From Treeline", or "From another app" when it isn't named; null for one of ours. */
    fun sharedFrom(): AppText? = sharedFromText(activity)

    /** The shared record's page in the app it came from, to open in the browser; null for one of ours or an app with no link. */
    val sharedLink: String?
        get() = activity.sharedFrom?.url

    /** Whether the viewer gave it a like. */
    val liked: Boolean
        get() = activity.viewer?.like != null

    /** Its photos this client can show, in order. */
    val media: ImmutableList<MediaItem> = activity.mediaItems()

    /** Whether it has a route the viewer was served. */
    val hasRoute: Boolean
        get() = record.polyline != null

    /**
     * Which tiles its card's mosaic shows (feed/feed-cards): the route and photos as the activity page lays them out; null with neither.
     */
    val mosaic: MediaMosaic? = MediaMosaic.of(record.polyline != null, media.size)

    /**
     * What the card previews ([CardPreviews], feed/feed-cards): a [CardPreview] token, [CardPreview.NONE] for nothing. It heads the card as
     * its [head] when it's a chart and there's no [mosaic], and shows under the figures otherwise ([previewBelow]).
     */
    val preview: String = CardPreviews.shown(record)

    /**
     * What opens the card, flush to its top and sides: the [mosaic] when there is one, else the preview's chart (a run's splits, a dive's
     * depth) on a tonal tile, else nothing, and the card opens with its author line.
     */
    val head: ActivityCardHead =
        when {
            mosaic != null -> ActivityCardHead.Mosaic
            preview == CardPreview.SPLITS || preview == CardPreview.DEPTH -> ActivityCardHead.Chart
            else -> ActivityCardHead.None
        }

    /** Whether the preview shows under the figures: it has one, and it didn't move up to be the [head] (a run's splits under its route). */
    val previewBelow: Boolean
        get() = preview != CardPreview.NONE && head != ActivityCardHead.Chart

    /** The preview's title ("Splits", "Depth", "Runs"), over it wherever it shows; null when it shows nothing. */
    fun previewTitle(): AppText? = preview.takeIf { it != CardPreview.NONE }?.let(CardPreviews::label)

    /** Whether a hairline sets the preview apart from the figures above it: only when it shows [previewBelow] them. */
    val separatesPreview: Boolean
        get() = previewBelow

    /**
     * Whether its labels' notices show above the [head], before any picture: a warning, which the athlete reads before seeing what it's
     * about. Other notices follow the author line.
     */
    val noticesFirst: Boolean
        get() = warn != null && head != ActivityCardHead.None

    /** The card's sparkline: its laps' splits or a dive's depth; null when it shows neither. */
    fun previewChart(units: UnitSystem): LineChart? =
        when (preview) {
            CardPreview.SPLITS -> CardPreviewCharts.splitsChart(record, units)
            CardPreview.DEPTH -> CardPreviewCharts.depthChart(record, units)
            else -> null
        }

    /** The summary beside the preview's title: the fastest and slowest laps, or the deepest point; null without a sparkline. */
    fun previewCaption(units: UnitSystem): AppText? =
        when (preview) {
            CardPreview.SPLITS -> CardPreviewCharts.splitsCaption(record, units)
            CardPreview.DEPTH -> CardPreviewCharts.depthCaption(record, units)
            else -> null
        }

    /** A ski day's first runs when the card shows its runs; empty otherwise. */
    fun runRows(units: UnitSystem): List<CardRunRow> =
        if (preview == CardPreview.RUNS) CardPreviewCharts.runRows(record, units) else emptyList()

    /** How many more runs there are than [runRows] lists; null when they're all listed or the card shows no runs. */
    fun moreRuns(): AppText? = if (preview == CardPreview.RUNS) CardPreviewCharts.moreRuns(record) else null

    /** Its route as a map draws it, broken at its gaps, for a native card's map image; null without one to draw. */
    val routeMap: RouteMap? = record.polyline?.let { RouteMap.of(it, record.polylineGaps) }

    /** Its route placed on a tile [width] by [height] with [pad] kept clear, broken at its gaps; null without one to draw. */
    fun routeShape(width: Double, height: Double, pad: Double): RouteShape? =
        record.polyline?.let { RouteShape.of(it, record.polylineGaps, width, height, pad) }

    /** The author, by the name the app shows them. */
    fun author(): AppText = LabelText.name(activity.author)

    /** Its non-public tier's badge beside the author; null for a public activity. */
    fun badge(): AppText? = VisibilityTexts.badge(activity.visibilityOrPublic)

    /** What a screen reader says for [badge]. */
    fun badgeDescription(): AppText? = VisibilityTexts.badgeDescription(activity.visibilityOrPublic)

    /**
     * Its start on its own clock, beside [now]'s day; [zone] is the viewer's, for a start with no offset. A shared activity that gives only
     * its day shows that date alone.
     */
    fun start(now: Instant, zone: TimeZone): AppText =
        if (activity.sharedFrom?.dateOnly == true) DateText.of(record.startedAt.toLocalDateTime(TimeZone.UTC).date)
        else StartText.of(record, now, zone)

    /** Whom it was done with (feed/group-activities); null for no one. */
    fun together(): AppText? = togetherWith(activity.group.orEmpty())

    /**
     * What follows the author's name on the card's author line, muted (feed/feed-cards): a separator, its [start], then whom it was done
     * with when anyone ("· Today at 7:12 AM · with Carol"). What recorded it is the activity page's, not the card's.
     */
    fun authorDetail(now: Instant, zone: TimeZone): AppText = authorDetail(start(now, zone))

    /** [authorDetail] under a heading that names its day (the feed's, `FeedDays`), which it doesn't repeat: "· 7:12 AM · with Carol". */
    fun authorDetailUnderItsDay(now: Instant, zone: TimeZone): AppText =
        authorDetail(if (activity.sharedFrom?.dateOnly == true) start(now, zone) else StartText.underItsDay(record, now, zone))

    private fun authorDetail(start: AppText): AppText {
        val withOthers = together()?.let { AppText.dotted(start, it) } ?: start
        // A shared activity names the app it came from after its start: "· Mar 3 · From Treeline".
        return AppText.named("card_after_author", sharedFrom()?.let { AppText.dotted(withOthers, it) } ?: withOthers)
    }

    /** The lines its labels show above it (`ModerationTexts.notices`). */
    fun notices(): List<NoticeText> = ModerationTexts.notices(decision, isOwn, warn)

    /**
     * What a screen reader says for the photo at [index] among its media: its description, else its place among them and the activity's
     * title, as the shared mosaic names it (feed/photo-descriptions).
     */
    fun photoLabel(index: Int): AppText = PhotoLabels.of((media.getOrNull(index) as? MediaItem.Photo)?.alt, index, media.size, record.title)

    /** Its title, or its type when untitled. */
    fun title(): AppText = record.title?.let { AppText.written(it) } ?: LabelText.activityType(type)

    /** What a screen reader says for its icon: its type beside a title, and nothing when the title already is the type. */
    fun typeDescription(): AppText? = if (record.title != null) LabelText.activityType(type) else null

    /** A dive's site, by name. */
    fun diveSite(): String? = record.dive?.site

    /**
     * The indoor venue it was at, by name, in a dive site's place (sites/venues); null unless the viewer may see the visit, which the
     * AppView serves only at the narrowest of the activity's tier and its Map category.
     */
    fun venue(): String? = activity.site?.takeIf { it.kind == SiteKind.VENUE }?.name

    /** The glyph of [venue]'s 16dp steel swatch: its lead facility's. */
    fun venueGlyph(): VenueGlyph = VenueTexts.leadGlyph(activity.site?.venue)

    /**
     * What the athlete wrote about it with its mentions, shown to two lines on a card. Not `description`, which Swift export leaves out
     * (dev/ios-swift-interop).
     */
    fun descriptionText(): MentionText? = record.description?.let { MentionText.of(it, activity.descriptionFacets) }

    /**
     * Its figures in [units] (`CardStatsText`). A climb whose ticks the viewer was served with a graded send (climbing/route-ticks,
     * feed/feed-cards) shows the hardest send ("5.11c Hardest") in place of distance, then its tick count ("3 Routes") when the sport's
     * figures leave room for it among [MAX_FIGURES].
     */
    fun stats(units: UnitSystem): List<LabeledText> {
        val usual = CardStatsText.of(record, units)
        val hardest = RouteTexts.cardHardest(activity.tickSummary) ?: return usual
        val rest = usual - setOfNotNull(CardStatsText.distance(record.sport, record.distance?.toDouble(), units))
        val routes = RouteTexts.cardRoutes(activity.tickSummary)?.takeIf { rest.size + 2 <= MAX_FIGURES }
        return listOfNotNull(hardest.labeled(), routes?.labeled()) + rest
    }

    private fun SignFigure.labeled() = LabeledText(label, value)

    /**
     * The line after the figures naming the goals it met (goals/goal-met-marks): one mark's words ("Weekly distance goal met"), "2 goals
     * met" for more, or none. Drawn in ink with the flag, never in the kudos colour.
     */
    fun goalsMet(): AppText? = GoalMetText.line(activity.goalsMet)

    /** On the owner's own, each detail category stored narrower than the activity, as its lock reads; none for anyone else's. */
    fun locks(): List<LockLine> = if (isOwn) locksOf(narrowerCategories(activity)) else emptyList()

    /** The label its photos are blurred under, as their cover names it; null when they aren't. */
    fun blurLabel(): AppText? = blur?.let(ModerationTexts::blur)

    /** Its likes in the action row, beside Like: "3", read "3 likes"; none at zero. */
    fun likes(): CardCount? = CardCount.of(activity.likeCount, "like_count")

    /** Its comments in the action row, which open its Comments screen: "1", read "1 comment"; none at zero. */
    fun comments(): CardCount? = CardCount.of(activity.commentCount, "comments_count")

    /** What a screen reader says a tap on [comments] does. */
    fun openComments(): AppText = AppText.named("card_open_comments")

    override fun equals(other: Any?): Boolean = other is ActivityCardContent && other.activity == activity && other.isOwn == isOwn

    override fun hashCode(): Int = activity.hashCode() * 31 + isOwn.hashCode()

    companion object {
        /** The most figures a card shows in its row. */
        const val MAX_FIGURES = 3

        /** [activity]'s card for the signed-in [viewerDid]. */
        fun of(activity: ActivityView, viewerDid: String): ActivityCardContent =
            ActivityCardContent(activity, isOwn = activity.author.did.value == viewerDid)

        /** "From Treeline", the app named [name] a shared activity came from, or "From another app" when it gives none. */
        fun sharedFromApp(name: String?): AppText =
            name?.let { AppText.named("shared_from_app", AppText.written(it)) } ?: AppText.named("shared_from_another_app")

        /** The app shared [activity] came from ([sharedFrom]); the activity page asks it too. */
        fun sharedFromText(activity: ActivityView): AppText? {
            val from = activity.sharedFrom ?: return null
            return sharedFromApp(from.name)
        }

        /** Whom an activity was done with: "with Bob", "with Bob and Carol", or "with Bob and 2 others"; null for no one. */
        fun togetherWith(partners: List<GroupPartner>): AppText? {
            val names = partners.map { LabelText.name(it.author) }
            return when (names.size) {
                0 -> null
                1 -> AppText.named("card_with_one", names[0])
                2 -> AppText.named("card_with_two", names[0], names[1])
                else ->
                    AppText.Plural(
                        "card_with_others",
                        names.size - 1,
                        persistentListOf(names[0], AppText.whole((names.size - 1).toLong())),
                    )
            }
        }

        private fun locksOf(categories: List<CategoryVisibility>): List<LockLine> = categories.mapNotNull { (category, visibility) ->
            val text = VisibilityTexts.lock(category, visibility) ?: return@mapNotNull null
            LockLine(text, VisibilityTexts.lockDescription(category, visibility) ?: text)
        }
    }
}
