package io.github.solcott.activitytracker.app.gear

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.settings.SettingsPage
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GearMainTotal
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.uistate.ContentState
import kotlin.math.roundToLong
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The signed-in athlete's gear: their collections, then items grouped by type, active items first and then the retired ones. */
@CircuitSerializable(SessionScope::class) data object GearListScreen : SettingsPage

/**
 * One item as a list shows it. [type] is a known `GearType` (one this client doesn't know is `other`), and [kind] one of its kinds or null.
 * [visibility] is a `Visibility` value. [totals] are its usage totals from the AppView (gear/gear-usage), of which the row shows
 * [mainTotal]; null while unknown (not yet read, or the read failed), when the row shows none.
 */
@Immutable
data class GearRow(
    val rkey: String,
    val name: String,
    val type: String,
    val kind: String?,
    val visibility: String,
    val photoUrl: String?,
    val mainTotal: GearMainTotal = GearType.mainTotal(type),
    val totals: GearTotals? = null,
    val retired: Boolean = false,
)

/** One of the athlete's gear collections as the list shows it: its name and how many of its items still exist. */
@Immutable data class GearCollectionRow(val rkey: String, val name: String, val count: Int)

/** The items of one [type], in name order. */
@Immutable data class GearGroup(val type: String, val items: ImmutableList<GearRow>)

/** The athlete's gear: their [collections] by name, [active] items grouped by type in picker order, then every [retired] one. */
@Immutable
data class GearLists(
    val active: ImmutableList<GearGroup> = persistentListOf(),
    val retired: ImmutableList<GearRow> = persistentListOf(),
    val collections: ImmutableList<GearCollectionRow> = persistentListOf(),
    /** How many devices the athlete marked as not gear, which the More card's Ignored devices row counts. */
    val ignoredSensors: Int = 0,
) {
    val isEmpty: Boolean
        get() = active.isEmpty() && retired.isEmpty() && collections.isEmpty()

    /** Whether the Collections section shows, with New collection: once the athlete has any gear or collection. */
    val showsCollections: Boolean
        get() = !isEmpty

    /** Whether the Collections section explains collections, in place of rows: while it shows and holds none. */
    val explainsCollections: Boolean
        get() = showsCollections && collections.isEmpty()
}

@Immutable data class GearListState(val content: ContentState<GearLists>, val eventSink: (GearListEvent) -> Unit) : CircuitUiState

sealed interface GearListEvent {
    data object Back : GearListEvent

    data object Retry : GearListEvent

    data object Add : GearListEvent

    data class Open(val rkey: String) : GearListEvent

    /** Opens the collection at [rkey]. */
    data class OpenCollection(val rkey: String) : GearListEvent

    /** Starts a new collection. */
    data object AddCollection : GearListEvent

    /** Opens the devices the athlete marked as not gear ([IgnoredSensorsScreen]). */
    data object OpenIgnoredSensors : GearListEvent
}

/** An item's main total split for a trailing stat: [value] over [unit] ([GearListTexts.totalParts]). */
@Immutable data class GearTotalParts(val value: AppText, val unit: AppText)

/** What the gear list says that follows a rule, chosen here for the shared and the native UI (dev/shared-display-text). */
object GearListTexts {
    /**
     * The line under an item's name: its kind (or its type when it has none) and who may see it, then Retired when [showRetired] and it is.
     */
    fun detail(row: GearRow, showRetired: Boolean): AppText {
        val detail =
            AppText.named(
                "gear_total_joined",
                row.kind?.let { GearTexts.kind(row.type, it) } ?: GearTexts.type(row.type),
                LabelText.visibility(row.visibility),
            )
        return if (showRetired && row.retired) AppText.named("gear_total_joined", detail, AppText.named("gear_retired")) else detail
    }

    /** The row's kind line: its kind within its type, or its type when it has none, "Gravel", "Helmet". */
    fun kind(row: GearRow): AppText = row.kind?.let { GearTexts.kind(row.type, it) } ?: GearTexts.type(row.type)

    /** A section's header: the gear [type]'s name, or Retired for the section of retired items, whose type is null. */
    fun section(type: String?): AppText = type?.let(GearTexts::type) ?: AppText.named("gear_retired")

    /** The item's one total in [units], or null while its totals are unknown, when the row shows none. */
    fun total(row: GearRow, units: UnitSystem): AppText? = row.totals?.let { GearTexts.mainTotal(row.mainTotal, it, units) }

    /**
     * The item's one total split for the row's trailing stat, value over unit: "3,200" over "km", "41,000" over "m" (vertical, which the
     * gear page leads with too), "12" over "dives", "120" over "h"; null while its totals are unknown, when the row shows none.
     */
    fun totalParts(row: GearRow, units: UnitSystem): GearTotalParts? = row.totals?.let { totalParts(row.mainTotal, it, units) }

    /** [totalParts] of [totals] for an item whose main total is [main]. */
    fun totalParts(main: GearMainTotal, totals: GearTotals, units: UnitSystem): GearTotalParts =
        when (main) {
            GearMainTotal.DISTANCE ->
                GearTotalParts(
                    AppText.whole(UnitConversions.toDistanceUnit(totals.distance.toDouble(), units).roundToLong()),
                    AppText.named(if (units == UnitSystem.Metric) "unit_symbol_km" else "unit_symbol_mi"),
                )
            GearMainTotal.DAYS_AND_VERTICAL ->
                GearTotalParts(
                    AppText.whole(UnitConversions.toElevationUnit(totals.elevationLoss.toDouble(), units).roundToLong()),
                    AppText.named(if (units == UnitSystem.Metric) "unit_symbol_m" else "unit_symbol_ft"),
                )
            GearMainTotal.DIVES -> {
                val dives = totals.dives ?: 0
                GearTotalParts(
                    AppText.whole(dives),
                    AppText.Plural("gear_unit_dives", dives.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), persistentListOf()),
                )
            }
            GearMainTotal.TIME ->
                GearTotalParts(
                    AppText.whole((totals.movingTime.toDouble() / SECONDS_PER_HOUR).roundToLong()),
                    AppText.named("gear_unit_hours"),
                )
        }

    /** The More card's Retired strip: the retired items' names, "Old road bike, Race flats"; null with none. */
    fun retiredSummary(retired: List<GearRow>): AppText? = AppText.joined(retired.map { AppText.written(it.name) })

    /** How many devices the athlete ignored, trailing the Ignored devices row: "2"; null with none. */
    fun ignoredCount(count: Int): AppText? = count.takeIf { it > 0 }?.let(AppText::whole)

    /** How many of a collection's items still exist: "4 items". */
    fun collectionCount(row: GearCollectionRow): AppText = AppText.count("gear_collection_count", row.count)
}
