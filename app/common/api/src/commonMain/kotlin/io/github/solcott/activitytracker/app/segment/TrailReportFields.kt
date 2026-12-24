package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailConditions
import io.github.solcott.activitytracker.lexicon.app.TrailPhotoView
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import io.github.solcott.activitytracker.lexicon.app.TrailReportView
import io.github.solcott.activitytracker.lexicon.app.WATER_TEMPS
import io.github.solcott.activitytracker.lexicon.app.canPostTrailUpdates
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.textFits
import io.github.solcott.activitytracker.lexicon.app.textLength
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * Reporting what a segment is like now (segments/trail-reports): the Conditions card, the report sheet, the add-photos screen, the share
 * confirmation and their events. The Segment presenter fills [eventSink], so the host declares no events of its own.
 */
@Immutable
data class ReportFields(
    /** The Conditions card; null when the segment has no reports and the viewer may not report, so the page leaves it out. */
    val card: ConditionsCard? = null,
    /** The report sheet, while it's open. */
    val sheet: ReportSheet? = null,
    /** The add-photos screen, while it's open over the sheet. */
    val addPhotos: AddPhotos? = null,
    /** Whether the sheet is asking before it posts a public copy of a photo from a non-public ride. */
    val confirmingShare: Boolean = false,
    /** Why the last post failed. */
    val error: UiError? = null,
    val eventSink: (ReportEvent) -> Unit = {},
)

/**
 * The Segment page's Conditions card. First the land manager's [official] band, when there is one. With current conditions: [lead] in large
 * type (Closed drawn in the error colour, [closed]), [leadLine] ("3 riders · latest 2 days ago"), the other [tags] with their riders, and
 * the newest [note]. Without: [empty] and [emptyDetail]. Then the [photos] strip with [morePhotos] over its last one and [seeAll], and, for
 * a viewer who may report, [ask] and the two actions.
 */
@Immutable
data class ConditionsCard(
    /** What the land manager says right now, as a band above the riders' conditions (segments/official-trail-status); null for nothing. */
    val official: OfficialStatusBand? = null,
    /**
     * What the trail's steward says (segments/trail-updates): its status leading the card, its notice, its tags and the next work day; null
     * for none. When it disagrees with the land manager, both statuses are its lines and [official] is null.
     */
    val steward: StewardCard? = null,
    val lead: AppText? = null,
    val closed: Boolean = false,
    val leadLine: AppText? = null,
    val tags: ImmutableList<AppText> = persistentListOf(),
    val note: ReportNote? = null,
    /** "7 reports" beside the title, from the reports list once read; null until then. */
    val count: AppText? = null,
    val empty: AppText? = null,
    val emptyDetail: AppText? = null,
    val photos: ImmutableList<PhotoThumb> = persistentListOf(),
    /** "+13" over the last photo when there are more than the strip shows. */
    val morePhotos: AppText? = null,
    val seeAll: AppText? = null,
    /** "You rode it 3 days ago. How was it?", for a recent rider when nothing is current. */
    val ask: AppText? = null,
    /** Report conditions and Add photos are offered: the AppView says the viewer may report, and this session can write. */
    val offersReport: Boolean = false,
    /** Whether the title opens every report; a crag's or spot's is a plain heading until someone reports. */
    val opensReports: Boolean = true,
    /** Whether Add photos sits beside Report conditions; a crag's photos are added in the report sheet alone. */
    val offersAddPhotos: Boolean = true,
    /** Change status, for a viewer who may post for the crag's steward or land manager (sites/crags); sends [ReportEvent.OpenStatus]. */
    val offersStatus: Boolean = false,
    /** Whether a closed official band steps the riders' lead down under it, as a steward's word does (a crag's card, sites/crags). */
    val bandLeads: Boolean = false,
    /**
     * A water spot's cells, one per group in its kind's order (sites/water-spots): each group's lead answer with how many named it, in
     * place of [lead]; [tags] are then its hazards. Empty for a trail or crag.
     */
    val cells: ImmutableList<ConditionCell> = persistentListOf(),
) {
    /** [cells] as a plain list, a copy, for Swift. */
    val shownCells: List<ConditionCell>
        get() = cells.toList()

    /** Whether the card leads with [cells], a water spot's. */
    val hasCells: Boolean
        get() = cells.isNotEmpty()

    /**
     * Whether the riders' lead steps down to a title: under a steward's word, or under a closed official band where that leads
     * ([bandLeads]), so the band stays the card's headline (DESIGN.md "The One Authority Rule").
     */
    val quietLead: Boolean
        get() = steward != null || (bandLeads && official?.closed == true)

    /** [tags] as a plain list, a copy, for Swift. */
    val shownTags: List<AppText>
        get() = tags.toList()

    /** [photos] as a plain list, a copy, for Swift. */
    val shownPhotos: List<PhotoThumb>
        get() = photos.toList()
}

/** The newest note: its [author]'s name, its [age] ("2d") and [text], whose mentions are coloured and open nothing: the card does. */
@Immutable
data class ReportNote(val author: String, val age: AppText, val text: MentionText) {
    /** Who wrote it and when, under the note: "Alice · 2d". */
    val byline: AppText
        get() = AppText.dotted(LabelText.name(author), age)
}

/** One photo in a strip: its [url], [alt] text, and, when a label asks it, the [blur] reason it's shown behind until tapped. */
@Immutable data class PhotoThumb(val url: String, val alt: String?, val blur: AppText? = null)

/**
 * The report sheet: what the viewer rode ([subtitle]), the tags as toggles in two groups, the [note] with its [noteCount], the [photos] to
 * add (at most [TrailReportRecord.MAX_IMAGES]), and whether Post report may be pressed ([canPost]) or is sending ([posting]).
 */
@Immutable
data class ReportSheet(
    val subtitle: AppText,
    val surface: ImmutableList<TagToggle>,
    val onTrail: ImmutableList<TagToggle>,
    val note: TextFieldState,
    val noteCount: AppText,
    val photos: ImmutableList<ReportPhotoChoice> = persistentListOf(),
    /** The [photos]' description sheet and reminder (feed/photo-descriptions). */
    val descriptions: PhotoDescriptions = PhotoDescriptions(),
    val posting: Boolean = false,
    /**
     * Whether the [note] fits [TrailReportRecord.MAX_NOTE_GRAPHEMES] ([TrailReportTexts.noteFits]); its counter shows as an error if not.
     */
    val noteFits: Boolean = true,
    /**
     * The organization clubs the viewer may post this report for (segments/trail-reports: owners, admins and stewards), offered as "Post as
     * Draper Trail Alliance (club)"; empty for none.
     */
    val clubs: ImmutableList<PostAsClub> = persistentListOf(),
    /** The club chosen from [clubs], by DID, or null to post as the viewer alone. */
    val asClub: String? = null,
    /** The sheet's question: "How's the trail?", or "How was the rock?" at a crag (sites/crags). */
    val title: AppText = AppText.named("trail_report_sheet_title"),
    /** [surface]'s heading ("Surface"); null for a sheet with one group of tags, shown without one. */
    val surfaceTitle: AppText? = AppText.named("trail_report_surface"),
    /** [onTrail]'s heading ("On the trail"); the group shows only while it has tags. */
    val onTrailTitle: AppText = AppText.named("trail_report_on_trail"),
    /** Whether photos can come from the viewer's own rides; a crag's report adds new photos alone (sites/crags). */
    val offersRides: Boolean = true,
    /** The public notice over Post report, saying where the photos stay: on the trail, or on the crag (sites/crags). */
    val notice: AppText = AppText.named("trail_report_public"),
    /** The photo limit under Photos; a crag's says nothing of rides, since its report takes none (sites/crags). */
    val photosLimit: AppText = AppText.named("trail_photos_limit"),
    /** A water spot's groups of tags, each under its heading, in place of [surface] and [onTrail] (sites/water-spots); empty elsewhere. */
    val groups: ImmutableList<TagGroup> = persistentListOf(),
    /** A water spot's water temperature stepper (sites/water-spots); null elsewhere. */
    val water: WaterStepper? = null,
    /** The [note]'s mentions (feed/mentions). */
    val mentions: MentionPickerState = MentionPickerState(),
) {
    /** [groups] as a plain list, a copy, for Swift. */
    val shownGroups: List<TagGroup>
        get() = groups.toList()

    /** [clubs] as a plain list, a copy, for Swift. */
    val shownClubs: List<PostAsClub>
        get() = clubs.toList()

    /** Whether the report is posted for [club]. */
    fun postsAs(club: PostAsClub): Boolean = asClub == club.did

    /** Post report needs a tag, a water temperature or a photo, a note that fits, and nothing being sent. */
    val canPost: Boolean
        get() =
            !posting &&
                noteFits &&
                (surface.any { it.selected } ||
                    onTrail.any { it.selected } ||
                    groups.any { g -> g.toggles.any { it.selected } } ||
                    water?.tenthsCelsius != null ||
                    photos.isNotEmpty())

    /** How many more photos may be added, for a picker's limit. */
    val room: Int
        get() = ReportPhotoChoice.room(photos.size, TrailReportRecord.MAX_IMAGES)

    /** Whether more photos may be added. */
    val canAddPhotos: Boolean
        get() = photos.size < TrailReportRecord.MAX_IMAGES

    /** [surface] as a plain list, a copy, for Swift. */
    val shownSurface: List<TagToggle>
        get() = surface.toList()

    /** [onTrail] as a plain list, a copy, for Swift. */
    val shownOnTrail: List<TagToggle>
        get() = onTrail.toList()

    /** [photos] as a plain list, a copy, for Swift. */
    val shownPhotos: List<ReportPhotoChoice>
        get() = photos.toList()
}

/**
 * One cell of a water spot's Conditions strip (sites/water-spots): its group's [label] over the lead answer and how many named it ([count],
 * "3"), or a dash when nobody answered. The water's lead is [temperature] in tenths of a degree Celsius, shown in the viewer's units.
 */
@Immutable
data class ConditionCell(val label: AppText, val value: AppText?, val temperature: Int? = null, val count: Int? = null) {
    /** The cell's answer in [units]: the value, the water in degrees ("16°"), or a dash. */
    fun shown(units: UnitSystem): AppText = value ?: temperature?.let { StatText.wholeTemperature(it.toLong(), units) } ?: StatText.missing

    /** How many named it, under the answer; null when nobody did. */
    val countText: AppText?
        get() = count?.let(AppText::whole)

    /** The whole cell for a screen reader: "Size, Waist–chest, from 3", or "Size, no reports". */
    fun spoken(units: UnitSystem): AppText =
        if (value == null && temperature == null) AppText.named("spot_cell_spoken_none", label)
        else AppText.named("spot_cell_spoken", label, shown(units), countText ?: AppText.whole(0))
}

/** A group of a water spot's report tags under its [title] (sites/water-spots): Size, Surface, Wind (one each) or Hazards (several). */
@Immutable
data class TagGroup(val title: AppText, val toggles: ImmutableList<TagToggle>) {
    /** [toggles] as a plain list, a copy, for Swift. */
    val shownToggles: List<TagToggle>
        get() = toggles.toList()
}

/**
 * A spot report's water temperature (sites/water-spots), in tenths of a degree Celsius as the record stores it, or null while not given. It
 * steps by whole degrees in the viewer's units, starting from [start]; both UIs send what [stepped] gives as [ReportEvent.WaterTemp].
 */
@Immutable
data class WaterStepper(val tenthsCelsius: Int?, val start: Int = DEFAULT_START) {
    /** The value in [units] ("16 °C"), or "optional" while not given. */
    fun shown(units: UnitSystem): AppText =
        tenthsCelsius?.let { StatText.wholeTemperature(it.toLong(), units) } ?: AppText.named("spot_report_water_optional")

    /** The temperature one whole degree warmer ([up]) or colder in [units], held within the record's range; [start] when none was given. */
    fun stepped(up: Boolean, units: UnitSystem): Int {
        val current = tenthsCelsius ?: return start.coerceIn(SiteReportRecord.WATER_TEMPS)
        val step = if (up) 1 else -1
        val next =
            if (units == UnitSystem.Imperial) {
                val f = (UnitConversions.celsiusToFahrenheit(current / TENTHS)).roundToInt() + step
                (UnitConversions.fahrenheitToCelsius(f.toDouble()) * TENTHS).roundToInt()
            } else {
                ((current / TENTHS).roundToInt() + step) * TENTHS.toInt()
            }
        return next.coerceIn(SiteReportRecord.WATER_TEMPS)
    }

    private companion object {
        const val TENTHS = 10.0
        const val DEFAULT_START = 160
    }
}

/** A club a report may be posted for: its [did] and its choice's [label], "Post as Draper Trail Alliance (club)". */
@Immutable
data class PostAsClub(val did: String, val name: String) {
    val label: AppText
        get() = AppText.named("trail_report_post_as_club", AppText.written(name))

    companion object {
        /**
         * The clubs among the viewer's [clubs] a report may be posted for: organizations where they hold owner, admin or steward, by name.
         * Every such organization is offered, steward or not: the AppView shows the club only while the role holds.
         */
        fun choices(clubs: List<ClubViewBasic>): ImmutableList<PostAsClub> =
            clubs
                .filter { it.canPostTrailUpdates }
                .sortedBy { it.displayName.lowercase() }
                .map { PostAsClub(it.did.value, it.displayName) }
                .toImmutableList()
    }
}

/**
 * The add-photos screen: the viewer's own [rides] that passed the segment with their photos, newest first; [picked] counts what the sheet
 * already holds plus what's ticked here; [loading] while the rides are read.
 */
@Immutable
data class AddPhotos(
    val rides: ImmutableList<RidePhotos> = persistentListOf(),
    val picked: Int = 0,
    val loading: Boolean = false,
) {
    /** "Add 2", once anything here is ticked; null before. */
    val addLabel: AppText?
        get() =
            rides
                .sumOf { r -> r.photos.count { it.selected } }
                .takeIf { it > 0 }
                ?.let { AppText.named("trail_photos_add", AppText.whole(it)) }

    /** [rides] as a plain list, a copy, for Swift. */
    val shownRides: List<RidePhotos>
        get() = rides.toList()
}

/** One of the viewer's rides with photos: its [title] ("Yesterday · Evening loop"), [visibility] label and [photos]. */
@Immutable
data class RidePhotos(val title: AppText, val visibility: AppText, val photos: ImmutableList<RidePhoto>) {
    val shownPhotos: List<RidePhoto>
        get() = photos.toList()
}

/** One photo of a ride: [key] names it in events; it can't be ticked once the report is full ([enabled]). */
@Immutable data class RidePhoto(val key: String, val url: String, val alt: String?, val selected: Boolean, val enabled: Boolean)

sealed interface ReportEvent {
    /** Opens the report sheet. */
    data object Open : ReportEvent

    /** Closes the sheet, dropping what it held. */
    data object Close : ReportEvent

    /** Turns the tag [value] on or off. */
    data class Toggle(val value: String) : ReportEvent

    /** Adds photos picked on the device (taken, or chosen from the library), already re-encoded without their metadata. */
    data class AddPicked(val photos: ImmutableList<PickedPhoto>) : ReportEvent {
        /** For Swift, whose export gives no initialiser to a class that takes an immutable collection (dev/ios-swift-interop). */
        constructor(photos: List<PickedPhoto>) : this(photos.toImmutableList())
    }

    /** Posts the report for the club [did], or as the viewer alone when null. */
    data class PostAs(val did: String?) : ReportEvent

    /** Removes the photo [key] from the sheet. */
    data class RemovePhoto(val key: String) : ReportEvent

    /** Opens the add-photos screen, from the card (opening the sheet too) or from the sheet. */
    data object OpenAddPhotos : ReportEvent

    /** Ticks or unticks the ride photo [key] on the add-photos screen. */
    data class TogglePhoto(val key: String) : ReportEvent

    /** Adds the ticked ride photos to the sheet and closes the add-photos screen. */
    data object AddTicked : ReportEvent

    /** Closes the add-photos screen without adding anything. */
    data object CloseAddPhotos : ReportEvent

    /** Posts the report; asks first when it shares a photo from a non-public ride. */
    data object Post : ReportEvent

    /** Answers the share question: post, or go back to the sheet. */
    data class ConfirmShare(val share: Boolean) : ReportEvent

    /** Opens every report on the segment, crag or spot. */
    data object OpenReports : ReportEvent

    /** Opens the photo at [index] of the card's strip in the viewer. */
    data class OpenPhoto(val index: Int) : ReportEvent

    data object DismissError : ReportEvent

    /** Opens the steward's status sheet, for a viewer who may post for the crag's steward ([ConditionsCard.offersStatus]). */
    data object OpenStatus : ReportEvent

    /** Sets a spot report's water temperature, in tenths of a degree Celsius ([WaterStepper.stepped]), or clears it with null. */
    data class WaterTemp(val tenths: Int?) : ReportEvent
}

/** The words trail reports show, which both UIs resolve (segments/trail-reports); the Trail page's card is [PathConditionsTexts]. */
@Suppress("TooManyFunctions") // One per line of the card, the sheet and the list, so both UIs read the same words.
object TrailReportTexts {
    /** How many photos the card's strip shows. */
    const val STRIP = 4

    /** A condition tag's name ("Downed tree"). */
    fun tag(value: String): AppText = AppText.named("trail_condition_$value")

    /** Whether [tag] is Closed's name, which both UIs mark in the error colour wherever a tag is listed. */
    fun isClosed(tag: AppText): Boolean = tag == tag(TrailCondition.CLOSED)

    /** [tags] by name, joined ("Muddy, Downed tree"). */
    fun tags(values: List<String>): AppText? = AppText.joined(values.map(::tag))

    /**
     * How long ago [at] was on [now]'s calendar in [zone]: "today", "yesterday", "3 days ago", then weeks from 14 days and months from 60.
     */
    fun age(at: Instant, now: Instant, zone: TimeZone): AppText {
        val days = at.toLocalDateTime(zone).date.daysUntil(now.toLocalDateTime(zone).date).coerceAtLeast(0)
        return when {
            days == 0 -> AppText.named("trail_age_today")
            days == 1 -> AppText.named("trail_age_yesterday")
            days < WEEKS_FROM -> AppText.count("trail_age_days", days)
            days < MONTHS_FROM -> AppText.count("trail_age_weeks", days / DAYS_PER_WEEK)
            else -> AppText.count("trail_age_months", days / DAYS_PER_MONTH)
        }
    }

    /**
     * The card for [segment] at [now] in [zone], or null when it has no reports or official status and the viewer may not report.
     * [canWrite] says whether this session can post; [reports] counts the reports listed, once read.
     */
    @Suppress("CyclomaticComplexMethod") // One null check per part of the card it fills.
    fun card(segment: SegmentView?, now: Instant, zone: TimeZone, canWrite: Boolean, reports: Int? = null): ConditionsCard? {
        val conditions = segment?.conditions
        val viewer = segment?.viewer
        val mayReport = canWrite && viewer?.canReportConditions == true
        val steward =
            TrailStewardTexts.card(
                segment?.officialStatus,
                TrailStewardTexts.leading(segment?.landManager, segment?.stewardship, now, segment?.raceOrganizer),
                segment?.nextWorkday,
                now,
                zone,
            )
        val official =
            segment?.officialStatus?.takeUnless { steward?.replacesOfficialBand == true }?.let { OfficialStatusTexts.band(it, now, zone) }
        val noStatus = official == null && steward == null
        if (conditions == null && !mayReport && noStatus) return null
        val current = conditions != null && conditions.riders > 0
        val photos = conditions?.photos.orEmpty().take(STRIP)
        val total = conditions?.photoCount ?: 0
        return ConditionsCard(
            official = official,
            steward = steward,
            lead = conditions?.lead?.let(::tag),
            closed = conditions?.lead == TrailCondition.CLOSED,
            leadLine = conditions?.takeIf { current }?.let { leadLine(it, now, zone) },
            tags = tagCounts(conditions),
            note = conditions?.latestNote?.let { note(it, now, zone) },
            count = reports?.let { AppText.countOrNull("trail_reports_count", it) },
            empty = AppText.named("trail_conditions_none").takeUnless { current },
            emptyDetail = conditions?.takeUnless { current }?.let { lastReport(it, now, zone) },
            photos = photos.map(::thumb).toImmutableList(),
            morePhotos = morePhotos(total, photos.size, STRIP),
            seeAll = seeAllPhotos(total, photos.size),
            ask = viewer?.lastEffortAt?.takeIf { mayReport && !current }?.let { AppText.named("trail_conditions_ask", age(it, now, zone)) },
            offersReport = mayReport,
        )
    }

    /**
     * The card for [segment] shown to a visitor who isn't signed in (segments/signed-out-segment-pages): Report conditions alone, always
     * offered, which asks them to sign in; no ask line and no Add photos.
     */
    fun signedOutCard(segment: SegmentView?, now: Instant, zone: TimeZone): ConditionsCard? =
        card(segment?.copy(viewer = SegmentViewerState(canReportConditions = true)), now, zone, canWrite = true)
            ?.copy(ask = null, offersAddPhotos = false)

    /** Each of [items] as its tag's name with how many gave it ("Muddy · 3"): the one line a trail's, a crag's and a spot's cards share. */
    fun <T> tagCounts(items: List<T>?, name: (T) -> AppText, count: (T) -> Int): ImmutableList<AppText> =
        items.orEmpty().map { AppText.named("trail_condition_count", name(it), AppText.whole(count(it))) }.toImmutableList()

    private fun tagCounts(conditions: TrailConditions?): ImmutableList<AppText> =
        tagCounts(conditions?.tags, { tag(it.value) }, { it.riders })

    /**
     * "Last report: Muddy, 3 weeks ago", for conditions no longer current; null when none was reported or tagged: the line a trail's, a
     * crag's and a spot's cards share, [tag] naming each of [tags].
     */
    fun lastReport(at: Instant?, tags: List<String>?, tag: (String) -> AppText, now: Instant, zone: TimeZone): AppText? {
        if (at == null) return null
        return AppText.joined(tags.orEmpty().map(tag))?.let { AppText.named("trail_conditions_last", it, age(at, now, zone)) }
    }

    private fun lastReport(conditions: TrailConditions, now: Instant, zone: TimeZone): AppText? =
        lastReport(conditions.lastReportAt, conditions.lastReportTags, ::tag, now, zone)

    /** "3 riders · latest 2 days ago". */
    fun leadLine(conditions: TrailConditions, now: Instant, zone: TimeZone): AppText? {
        val latest = conditions.latestAt ?: return null
        val riders = conditions.leadRiders ?: conditions.riders
        return AppText.Plural("trail_conditions_riders", riders, persistentListOf(AppText.whole(riders), age(latest, now, zone)))
    }

    /** A report's note line. */
    fun note(report: TrailReportView, now: Instant, zone: TimeZone): ReportNote? =
        report.note?.let { ReportNote(report.author.shownName, age(report.indexedAt, now, zone), MentionText.of(it, report.noteFacets)) }

    /** A strip photo, blurred behind its label's reason when the report or its author carries a media label. */
    fun thumb(photo: TrailPhotoView): PhotoThumb =
        PhotoThumb(
            url = photo.image.fullsize,
            alt = photo.image.alt,
            blur = ModerationDecision.mediaOf(photo.labels, photo.author.labels)?.let(ModerationTexts::blur),
        )

    /** Why [report]'s photos are blurred, when it or its author carries a media label; null when they show. */
    fun blurOf(report: TrailReportView): AppText? =
        ModerationDecision.mediaOf(report.labels, report.author.labels)?.let(ModerationTexts::blur)

    /** The report sheet's subtitle: the segment's name and when the viewer rode it. */
    fun subtitle(segment: SegmentView, now: Instant, zone: TimeZone): AppText {
        val name = AppText.written(segment.currentName)
        val rode = segment.viewer?.lastEffortAt ?: return name
        return AppText.named("trail_report_rode", name, age(rode, now, zone))
    }

    /** The sheet's tag toggles: [TrailCondition.surface] or [TrailCondition.onTrail], with [selected] on. */
    fun toggles(values: List<String>, selected: Set<String>): ImmutableList<TagToggle> =
        values.map { TagToggle(it, tag(it), it in selected) }.toImmutableList()

    /** How long a [note] is as it posts: trimmed, in graphemes ([ActivityRecord.textLength]), as the AppView counts them. */
    fun noteLength(note: String): Int = ActivityRecord.textLength(note.trim())

    /**
     * Whether [note] fits [max] graphemes (by default a trail report's, [TrailReportRecord.MAX_NOTE_GRAPHEMES]) and its byte limit
     * ([ActivityRecord.textFits]); nothing refuses typing, so Post is held back instead.
     */
    fun noteFits(note: String, max: Int = TrailReportRecord.MAX_NOTE_GRAPHEMES): Boolean = ActivityRecord.textFits(note.trim(), max)

    /** "Last 14 days" over the [current] reports, "Older" over the rest. */
    fun heading(current: Boolean): AppText = AppText.named(if (current) "trail_reports_recent" else "trail_reports_older")

    /** [heading] with its section's [count]: "Last 14 days · 5 reports", "Older · 3". */
    fun heading(current: Boolean, count: Int): AppText =
        AppText.dotted(heading(current), if (current) AppText.count("trail_reports_count", count) else AppText.whole(count))

    /** A report strip's summary: its tags and how many photos it has ("Muddy, Downed tree · 2 photos"); null with neither. */
    fun summary(row: TrailReportRow): AppText? =
        AppText.dotted(listOfNotNull(AppText.joined(row.tags.toList()), AppText.countOrNull("trail_report_photos", row.photos.size)))

    /** "82 / 300" under the note: its [length] against [max] graphemes, by default a trail report's. */
    fun noteCount(length: Int, max: Int = TrailReportRecord.MAX_NOTE_GRAPHEMES): AppText =
        AppText.named("trail_report_note_count", AppText.whole(length), AppText.whole(max))

    /** Whether [report] is still in the conditions window at [now]: as the AppView says, or 14 days since it was indexed. */
    fun isCurrent(report: TrailReportView, now: Instant): Boolean = isCurrent(report.current, report.indexedAt, now)

    /** Whether a report indexed [at], which the AppView said was [current], still is at [now]. */
    fun isCurrent(current: Boolean, at: Instant, now: Instant): Boolean = current && now - at < CURRENT

    private val CURRENT = 14.days
    private const val WEEKS_FROM = 14
    private const val MONTHS_FROM = 60
    private const val DAYS_PER_WEEK = 7
    private const val DAYS_PER_MONTH = 30
}

/** "+12" over a full strip of [strip] photos, when [total] has more than the [shown] ones. */
fun morePhotos(total: Int, shown: Int, strip: Int): AppText? =
    (total - shown).takeIf { it > 0 && shown == strip }?.let { AppText.named("trail_photos_more", AppText.whole(it)) }

/** "See all 16", when [total] has more photos than the [shown] ones. */
fun seeAllPhotos(total: Int, shown: Int): AppText? =
    total.takeIf { it > shown }?.let { AppText.named("trail_photos_see_all", AppText.whole(it)) }
