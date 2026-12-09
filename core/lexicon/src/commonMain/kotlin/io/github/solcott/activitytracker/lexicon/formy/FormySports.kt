package io.github.solcott.activitytracker.lexicon.formy

import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport

/** What a `space.for-my.activity` says it is: the four orthogonal fields of for-my.space's `/docs/sports`. */
data class FormyKind(
    val sport: String,
    val discipline: String? = null,
    /** Null for outdoor, which absent means. */
    val environment: String? = null,
    val motorAssist: Boolean = false,
)

/**
 * The table between for-my.space's sports and ours (feed/formy-activities), used both ways: reading another app's record as one of our
 * sports, and (formy-write) writing ours as theirs. Most rows of [TABLE] go both ways; `readOnly` ones only read a for-my kind we have no
 * exact match for, and `writeOnly` ones only write a kind of ours for-my.space has no exact match for. A kind with no row falls back as
 * for-my.space's readers do: without motor assist, then environment, then discipline, and last to [Sport.OTHER].
 */
object FormySports {
    private class Row(val formy: FormyKind, val ours: ActivityType, val reads: Boolean, val writes: Boolean)

    /** For-my.space's sport values (`space.for-my.activity#sport`'s known values). */
    object Values {
        const val RUN = "run"
        const val RIDE = "ride"
        const val SWIM = "swim"
        const val WALK = "walk"
        const val HIKE = "hike"
        const val ROWING = "rowing"
        const val PADDLE = "paddle"
        const val SURF = "surf"
        const val KITESURF = "kitesurf"
        const val WINDSURF = "windsurf"
        const val SAIL = "sail"
        const val CLIMB = "climb"
        const val SKI = "ski"
        const val SKI_TOURING = "ski_touring"
        const val NORDIC_SKI = "nordic_ski"
        const val SNOWBOARD = "snowboard"
        const val STRENGTH = "strength"
        const val MOBILITY = "mobility"
        const val WELLNESS = "wellness"
        const val WHEELCHAIR = "wheelchair"
        const val OTHER = "other"

        const val INDOOR = "indoor"
        const val VIRTUAL = "virtual"
        const val OUTDOOR = "outdoor"
    }

    private val TABLE: List<Row> = buildList {
        @Suppress("LongParameterList") // A table row: their kind, ours, and which ways it maps, each defaulted but the first three.
        fun row(
            sport: String,
            discipline: String?,
            ours: String,
            sub: String? = null,
            environment: String? = null,
            motor: Boolean = false,
            reads: Boolean = true,
            writes: Boolean = true,
        ) = add(Row(FormyKind(sport, discipline, environment, motor), ActivityType(ours, sub), reads, writes))
        fun readOnly(sport: String, discipline: String?, ours: String, sub: String? = null, environment: String? = null) =
            row(sport, discipline, ours, sub, environment, writes = false)
        fun writeOnly(sport: String, discipline: String?, ours: String, sub: String? = null, environment: String? = null) =
            row(sport, discipline, ours, sub, environment, reads = false)

        with(Values) {
            row(RUN, null, Sport.RUN)
            readOnly(RUN, "road", Sport.RUN)
            row(RUN, "trail", Sport.RUN, SubSport.TRAIL)
            row(RUN, "track", Sport.RUN, SubSport.TRACK)
            row(RUN, "track", Sport.RUN, SubSport.INDOOR_TRACK, environment = INDOOR)
            row(RUN, null, Sport.RUN, SubSport.TREADMILL, environment = INDOOR)
            row(RUN, null, Sport.RUN, SubSport.VIRTUAL, environment = VIRTUAL)

            row(WALK, null, Sport.WALK)
            row(WALK, null, Sport.WALK, SubSport.INDOOR, environment = INDOOR)
            writeOnly(WALK, null, Sport.WALK, SubSport.TREADMILL, environment = INDOOR)
            row(HIKE, null, Sport.HIKE)
            row(HIKE, "mountaineering", Sport.MOUNTAINEERING)
            row(HIKE, "snowshoe", Sport.SNOWSHOE)

            row(RIDE, null, Sport.RIDE)
            row(RIDE, "road", Sport.RIDE, SubSport.ROAD)
            row(RIDE, "gravel", Sport.RIDE, SubSport.GRAVEL)
            row(RIDE, "cyclocross", Sport.RIDE, SubSport.CYCLOCROSS)
            row(RIDE, "mtb", Sport.RIDE, SubSport.MOUNTAIN)
            row(RIDE, "mtb", Sport.RIDE, SubSport.E_MOUNTAIN, motor = true)
            row(RIDE, null, Sport.RIDE, SubSport.E_BIKE, motor = true)
            readOnly(RIDE, "track", Sport.RIDE)
            row(RIDE, null, Sport.RIDE, SubSport.INDOOR, environment = INDOOR)
            row(RIDE, null, Sport.RIDE, SubSport.VIRTUAL, environment = VIRTUAL)
            row(RIDE, "handcycle", Sport.HANDCYCLE)
            row(RIDE, "handcycle", Sport.HANDCYCLE, SubSport.INDOOR, environment = INDOOR)
            row(WHEELCHAIR, null, Sport.WHEELCHAIR)

            row(SWIM, null, Sport.SWIM)
            row(SWIM, "pool", Sport.SWIM, SubSport.POOL, environment = INDOOR)
            readOnly(SWIM, "pool", Sport.SWIM, SubSport.POOL)
            row(SWIM, "open_water", Sport.SWIM, SubSport.OPEN_WATER)

            row(ROWING, null, Sport.ROW)
            row(ROWING, null, Sport.ROW, SubSport.INDOOR, environment = INDOOR)
            row(ROWING, null, Sport.ROW, SubSport.VIRTUAL, environment = VIRTUAL)
            // We have no generic paddle; a boat not said reads as a kayak, the commonest.
            readOnly(PADDLE, null, Sport.KAYAK)
            row(PADDLE, "kayak", Sport.KAYAK)
            row(PADDLE, "canoe", Sport.CANOE)
            row(PADDLE, "paddleboard", Sport.SUP)
            row(SURF, null, Sport.SURF)
            row(KITESURF, null, Sport.KITEBOARD)
            row(WINDSURF, null, Sport.WINDSURF)
            row(SAIL, null, Sport.SAIL)

            row(CLIMB, null, Sport.CLIMB)
            row(CLIMB, "boulder", Sport.CLIMB, SubSport.BOULDERING)
            row(CLIMB, null, Sport.CLIMB, SubSport.INDOOR, environment = INDOOR)
            readOnly(CLIMB, "boulder", Sport.CLIMB, SubSport.INDOOR, environment = INDOOR)

            row(SKI, null, Sport.SKI)
            readOnly(SKI, "telemark", Sport.SKI)
            row(SKI_TOURING, null, Sport.SKI, SubSport.BACKCOUNTRY)
            readOnly(SKI_TOURING, "telemark", Sport.SKI, SubSport.BACKCOUNTRY)
            row(SKI_TOURING, "splitboard", Sport.SNOWBOARD, SubSport.BACKCOUNTRY)
            row(SNOWBOARD, null, Sport.SNOWBOARD)
            row(NORDIC_SKI, null, Sport.XC_SKI)
            row(NORDIC_SKI, "classic", Sport.XC_SKI, SubSport.CLASSIC)
            row(NORDIC_SKI, "skate", Sport.XC_SKI, SubSport.SKATE)
            row(NORDIC_SKI, "roller", Sport.XC_SKI, SubSport.ROLLER)
            readOnly(NORDIC_SKI, "off_track", Sport.XC_SKI)
            row(NORDIC_SKI, null, Sport.XC_SKI, SubSport.INDOOR, environment = INDOOR)

            row(STRENGTH, null, Sport.STRENGTH)
            readOnly(STRENGTH, "weight_training", Sport.STRENGTH)
            row(STRENGTH, "crossfit", Sport.STRENGTH, SubSport.CROSSFIT)
            row(STRENGTH, "hiit", Sport.HIIT)
            row(MOBILITY, null, Sport.MOBILITY)
            row(MOBILITY, "yoga", Sport.YOGA)
            row(MOBILITY, "pilates", Sport.PILATES)
            row(WELLNESS, null, Sport.RECOVERY)
            row(OTHER, null, Sport.OTHER)
        }
    }

    private val byFormy: Map<FormyKind, ActivityType> =
        TABLE.filter { it.reads }
            .associate { it.formy to it.ours }
            .also {
                check(it.size == TABLE.count { row -> row.reads }) { "two rows read one for-my kind" }
            }

    private val byOurs: Map<ActivityType, FormyKind> =
        TABLE.filter { it.writes }
            .associate { it.ours to it.formy }
            .also {
                check(it.size == TABLE.count { row -> row.writes }) { "two rows write one of our kinds" }
            }

    /** Every for-my kind the table reads, for tests. */
    val formyKinds: List<FormyKind>
        get() = byFormy.keys.toList()

    /** Every kind of ours the table writes back, for tests. */
    val ourKinds: List<ActivityType>
        get() = byOurs.keys.toList()

    /**
     * Our kind for the record's fields, read as for-my.space tells readers to: an environment of `outdoor` is absent, and what the table
     * doesn't know falls back to the sport alone, then [Sport.OTHER].
     */
    fun toOurs(sport: String, discipline: String?, environment: String?, motorAssist: Boolean?): ActivityType {
        val kind = FormyKind(sport, discipline, environment?.takeUnless { it == Values.OUTDOOR }, motorAssist == true)
        return sequenceOf(
                kind,
                kind.copy(motorAssist = false),
                kind.copy(motorAssist = false, environment = null),
                // An unknown discipline still keeps its environment: an indoor unicycle ride is an indoor ride.
                kind.copy(motorAssist = false, discipline = null),
                kind.copy(motorAssist = false, environment = null, discipline = null),
            )
            .firstNotNullOfOrNull(byFormy::get) ?: ActivityType(Sport.OTHER)
    }

    /** [record]'s kind as ours. */
    fun toOurs(record: FormyActivityRecord): ActivityType = toOurs(record.sport, record.discipline, record.environment, record.motorAssist)

    /** Our [kind] as for-my.space's, through its generic form when its sub-sport has no row, else `other`. */
    fun toFormy(kind: ActivityType): FormyKind = byOurs[kind] ?: byOurs[ActivityType(kind.sport)] ?: FormyKind(Values.OTHER)
}
