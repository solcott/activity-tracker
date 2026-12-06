package io.github.solcott.activitytracker.app.gear

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.knownKind
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/**
 * What the gear and collection forms say, chosen here for the shared and the native UI (dev/shared-display-text). The states' getters
 * ([EditGearState.kindLabel] and the rest) ask these with their own values.
 */
@Suppress("TooManyFunctions") // Every line Edit gear and Edit collection show, chosen once for both UIs.
object EditGearTexts {
    /** That the item's last save hasn't reached the athlete's server yet: shown at the top of the form until it's sent. */
    val saveWaiting: AppText
        get() = AppText.named("gear_save_waiting")

    /** "Add gear" or "Edit gear". */
    fun title(isNew: Boolean): AppText = AppText.named(if (isNew) "gear_new_title" else "gear_edit_title")

    /** The retire button: Put back in use for a retired item, else Retire. */
    fun retire(retired: Boolean): AppText = AppText.named(if (retired) "gear_unretire" else "gear_retire")

    /** "New collection" or "Edit collection". */
    fun collectionTitle(isNew: Boolean): AppText = AppText.named(if (isNew) "gear_collection_new" else "gear_collection_edit_title")

    /** [kind]'s name within [type], or None when it has no kind. */
    fun kind(type: String, kind: String?): AppText = kind?.let { GearTexts.kind(type, it) } ?: AppText.named("gear_kind_none")

    /** The sports' names joined ("Ride, Run"), or "Any sport" for none. */
    fun sports(sports: List<String>): AppText = LabelText.sports(sports, none = AppText.named("gear_sports_none"))

    /** The activity types' names joined, or "No activity types" for none. */
    fun defaultFor(types: List<ActivityType>): AppText =
        AppText.joined(types.map(LabelText::activityType)) ?: AppText.named("gear_default_for_none")

    /** "Starting distance (km)" or "(mi)", in [units]. */
    fun startingDistance(units: UnitSystem): AppText =
        AppText.named(
            when (units) {
                UnitSystem.Metric -> "gear_starting_distance_km"
                UnitSystem.Imperial -> "gear_starting_distance_mi"
            },
        )

    /** "Add photo" with none, "Change photo" with one. */
    fun photoAction(photo: GearPhoto?): AppText = AppText.named(if (photo == null) "gear_photo_add" else "gear_photo_change")

    /** "Mounted on Gravel bike since 2026-07-01". */
    fun mountedOn(mounted: GearMountedOn): AppText =
        AppText.named("gear_mounted_on_since", AppText.written(mounted.name), date(mounted.since))

    /** "Retired 2026-08-01". */
    fun retiredOn(date: LocalDate): AppText = AppText.named("gear_retired_on", date(date))

    /** The Type strip's summary: the type, then its kind when it has one, "Bike · Gravel". */
    fun typeSummary(type: String, kind: String?): AppText =
        GearType.knownKind(type, kind)?.let { AppText.dotted(GearTexts.type(type), GearTexts.kind(type, it)) } ?: GearTexts.type(type)

    /** The Name and notes strip's summary: the name, then the notes ("Gravel bike · Bought used in 2024"); "No name yet" without one. */
    fun nameSummary(name: String, notes: String): AppText {
        val named = name.trim().ifEmpty { null }?.let(AppText::written) ?: AppText.named("gear_name_summary_none")
        val noted = notes.trim().ifEmpty { null } ?: return named
        return AppText.dotted(named, AppText.written(noted))
    }

    /** The Brand, model and weight strip's summary: "Rivendell Appaloosa · 11.2 kg" (or lb), "No brand or model" with none. */
    fun makerSummary(brand: String, model: String, weightGrams: String, units: UnitSystem): AppText {
        val maker = listOf(brand.trim(), model.trim()).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }?.let(AppText::written)
        val weight = weightGrams.trim().toLongOrNull()?.takeIf { it > 0 }?.let { StatText.weight(it, units) }
        return listOfNotNull(maker, weight).let(AppText::dotted) ?: AppText.named("gear_maker_summary_none")
    }

    /** The Photo strip's summary: "Added" or "No photo". */
    fun photoSummary(photo: GearPhoto?): AppText =
        AppText.named(if (photo == null) "gear_photo_summary_none" else "gear_photo_summary_added")

    /**
     * The Before tracking strip's summary from the fields as typed ([distance] in [units], [hours]) and the acquired date: "2,000 km · 100
     * h · acquired Mar 2, 2024"; "Nothing before tracking" with none of them.
     */
    fun startingSummary(distance: String, hours: String, acquiredOn: LocalDate?, units: UnitSystem): AppText {
        val parts =
            listOfNotNull(
                parseDecimal(distance)
                    ?.takeIf { it > 0 }
                    ?.let {
                        AppText.named(
                            if (units == UnitSystem.Metric) "unit_distance_km" else "unit_distance_mi",
                            AppText.written(number(it)),
                        )
                    },
                parseDecimal(hours)?.takeIf { it > 0 }?.let { AppText.named("gear_total_hours", AppText.written(number(it))) },
                acquiredOn?.let { AppText.named("gear_acquired_on", date(it)) },
            )
        return parts.let(AppText::dotted) ?: AppText.named("gear_starting_summary_none")
    }

    /** The save bar's first line: "New item" or "New collection" for a new one; else how many changes ("2 changes"), or "No changes". */
    fun changesTitle(changes: List<GearChange>, isNew: Boolean = false, collection: Boolean = false): AppText =
        when {
            isNew -> AppText.named(if (collection) "gear_collection_new" else "gear_new_item")
            changes.isEmpty() -> AppText.named("edit_no_changes")
            else -> AppText.count("edit_changes", changes.size)
        }

    /**
     * The save bar's second line: what changed, by strip ("Name and notes, Sports"), "Nothing to save yet" when nothing did, and for a new
     * one without a name yet ([named] false) "Name it to save".
     */
    fun changesLine(changes: List<GearChange>, isNew: Boolean = false, named: Boolean = true): AppText =
        when {
            isNew && !named -> AppText.named("gear_name_to_save")
            else -> AppText.joined(changes.map { it.name }) ?: AppText.named("edit_nothing_to_save")
        }

    /** Under Retire while the form has unsaved changes. */
    val saveFirst: AppText = AppText.named("edit_save_first")

    /** The form's headed cards. */
    val aboutTitle: AppText = AppText.named("edit_about_it")
    val usageTitle: AppText = AppText.named("gear_edit_usage")
    val audienceTitle: AppText = AppText.named("edit_change_visibility")
    val lifeTitle: AppText = AppText.named("gear_edit_life")

    private fun number(value: Double): String =
        if (value % 1.0 == 0.0) formatWhole(value.toLong()) else formatDecimal(value, decimals = 1, trimZeros = true)

    /** A day as the forms show it, written out as every date is: "Jul 1, 2026". */
    fun date(date: LocalDate): AppText = DateText.of(date)
}

/** The longest each field of the gear and collection forms takes, in characters, as both UIs limit typing. */
object EditGearLimits {
    val name: Int = GearItemRecord.MAX_NAME_GRAPHEMES

    /** The brand's and the model's. */
    val brand: Int = GearItemRecord.MAX_BRAND_GRAPHEMES
    val notes: Int = GearItemRecord.MAX_NOTES_GRAPHEMES

    /** Whole grams, as digits only. */
    val weightDigits: Int
        get() = WEIGHT_DIGITS

    /** Room for a used bike's 100,000 km, or a helmet's thousands of hours, to a decimal. */
    val starting: Int
        get() = STARTING_CHARS

    val collectionName: Int = GearCollectionRecord.MAX_NAME_GRAPHEMES
    val collectionNotes: Int = GearCollectionRecord.MAX_NOTES_GRAPHEMES
}

private const val WEIGHT_DIGITS = 7
private const val STARTING_CHARS = 9

/** The strips of the gear and collection forms, which [GearChange] names: the save bar counts and names what's unsaved by these. */
enum class GearPart {
    /** The item's type and kind (not `Type`, which Swift can't name an enum case). */
    ItemType,
    NameAndNotes,
    Maker,
    Photo,
    Sports,
    Defaults,
    Starting,
    Visibility,
    Collections,

    /** A collection's members and their order. */
    Items,
}

/** One unsaved change on Edit gear or Edit collection, by the [part] it's in (a class, since a list of enums can't reach Swift). */
@Immutable
data class GearChange(val part: GearPart) {
    /** Its name in the save bar's line. */
    val name: AppText
        get() =
            AppText.named(
                when (part) {
                    GearPart.ItemType -> "gear_type"
                    GearPart.NameAndNotes -> "gear_change_name"
                    GearPart.Maker -> "gear_change_maker"
                    GearPart.Photo -> "gear_photo"
                    GearPart.Sports -> "gear_sports"
                    GearPart.Defaults -> "gear_change_defaults"
                    GearPart.Starting -> "gear_change_starting"
                    GearPart.Visibility -> "edit_change_visibility"
                    GearPart.Collections -> "gear_collections"
                    GearPart.Items -> "gear_collection_items"
                },
            )

    companion object {
        /** The changes made, in the order the form shows their strips, each part once. */
        fun of(changed: Set<GearPart>): ImmutableList<GearChange> =
            GearPart.entries.filter { it in changed }.map(::GearChange).toImmutableList()
    }
}

/** One of the kinds the gear form's Kind menu offers: [kind], null for None, with its [label]. */
@Immutable data class GearKindOption(val kind: String?, val label: AppText)
