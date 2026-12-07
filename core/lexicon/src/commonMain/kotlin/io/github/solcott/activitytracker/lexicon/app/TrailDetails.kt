package io.github.solcott.activitytracker.lexicon.app

// What the generated `feed.defs` trail detail types can't state: the source of each detail, and the rules for reading, replacing and
// suggesting one detail of a [TrailAttributes]. [TrailDetail.all] lists the details in the order the Trail details cards show them (the
// plain difficulty first, then the specialist scales), which is the lexicon's `knownValues` order.

/** The source of [detail], a [TrailDetail] name; null when none is known. */
@Suppress("CyclomaticComplexMethod")
fun TrailSources.of(detail: String): String? =
    when (detail) {
        TrailDetail.SURFACE -> surface
        TrailDetail.SMOOTHNESS -> smoothness
        TrailDetail.SAC_SCALE -> sacScale
        TrailDetail.MTB_SCALE -> mtbScale
        TrailDetail.MTB_SCALE_IMBA -> mtbScaleImba
        TrailDetail.MTB_SCALE_UPHILL -> mtbScaleUphill
        TrailDetail.PISTE_DIFFICULTY -> pisteDifficulty
        TrailDetail.PISTE_GROOMING -> pisteGrooming
        TrailDetail.TRAIL_CLASS -> trailClass
        TrailDetail.DIFFICULTY -> difficulty
        TrailDetail.VISIBILITY -> visibility
        TrailDetail.WIDTH -> width
        TrailDetail.GRADE -> grade
        TrailDetail.LIT -> lit
        TrailDetail.DOG -> dog
        TrailDetail.HORSE -> horse
        TrailDetail.WHEELCHAIR -> wheelchair
        TrailDetail.SEASON -> season
        TrailDetail.OPERATOR -> operator
        TrailDetail.WEBSITE -> website
        else -> null
    }

/** Sources keyed by [TrailDetail] name, dropping any outside [TrailSource.imports]. */
@Suppress("CyclomaticComplexMethod")
fun TrailSources.Companion.of(byDetail: Map<String, String>): TrailSources? {
    val known = byDetail.filterValues { it in TrailSource.imports }
    if (known.isEmpty()) return null
    return TrailSources(
        surface = known[TrailDetail.SURFACE],
        smoothness = known[TrailDetail.SMOOTHNESS],
        sacScale = known[TrailDetail.SAC_SCALE],
        mtbScale = known[TrailDetail.MTB_SCALE],
        mtbScaleImba = known[TrailDetail.MTB_SCALE_IMBA],
        mtbScaleUphill = known[TrailDetail.MTB_SCALE_UPHILL],
        pisteDifficulty = known[TrailDetail.PISTE_DIFFICULTY],
        pisteGrooming = known[TrailDetail.PISTE_GROOMING],
        trailClass = known[TrailDetail.TRAIL_CLASS],
        difficulty = known[TrailDetail.DIFFICULTY],
        visibility = known[TrailDetail.VISIBILITY],
        width = known[TrailDetail.WIDTH],
        grade = known[TrailDetail.GRADE],
        lit = known[TrailDetail.LIT],
        dog = known[TrailDetail.DOG],
        horse = known[TrailDetail.HORSE],
        wheelchair = known[TrailDetail.WHEELCHAIR],
        season = known[TrailDetail.SEASON],
        operator = known[TrailDetail.OPERATOR],
        website = known[TrailDetail.WEBSITE],
    )
}

/** The sources a record's [TrailSources] may name. */
val TrailSource.imports: List<String>
    get() = TRAIL_SOURCE_IMPORTS

private val TRAIL_SOURCE_IMPORTS = listOf(TrailSource.OSM, TrailSource.USFS, TrailSource.NPS, TrailSource.BLM, TrailSource.LOCAL)

/** The details riders may suggest: all but the official ([TRAIL_CLASS], [OPERATOR], [WEBSITE]) and the measured ([GRADE]). */
val TrailDetail.suggestable: List<String>
    get() = SUGGESTABLE_DETAILS

private val SUGGESTABLE_DETAILS =
    TrailDetail.all - setOf(TrailDetail.TRAIL_CLASS, TrailDetail.GRADE, TrailDetail.OPERATOR, TrailDetail.WEBSITE)

/** [TrailAttributes.widthCm] a suggested width kind stores: the middle of each kind's range. */
val TrailDetail.SINGLETRACK_CM: Int
    get() = 100
val TrailDetail.DOUBLETRACK_CM: Int
    get() = 200
val TrailDetail.ROAD_WIDTH_CM: Int
    get() = 400

/** The width kinds' stored values, narrowest first, as a suggestion offers them. */
val TrailDetail.widthKinds: List<Int>
    get() = WIDTH_KINDS

private val WIDTH_KINDS = listOf(TrailDetail.SINGLETRACK_CM, TrailDetail.DOUBLETRACK_CM, TrailDetail.ROAD_WIDTH_CM)

/** Where each width kind starts, as the Width row reads it (segments/trail-attributes). */
val TrailDetail.DOUBLETRACK_FROM_CM: Int
    get() = 150
val TrailDetail.ROAD_WIDTH_FROM_CM: Int
    get() = 300

/** The width kind's stored value for [widthCm]. */
fun TrailDetail.widthKind(widthCm: Int): Int =
    when {
        widthCm < DOUBLETRACK_FROM_CM -> SINGLETRACK_CM
        widthCm < ROAD_WIDTH_FROM_CM -> DOUBLETRACK_CM
        else -> ROAD_WIDTH_CM
    }

/** [trail]'s fields for [detail] alone, with a width as its kind's value; null when it holds none of them. */
@Suppress("CyclomaticComplexMethod")
fun TrailDetail.valueOf(trail: TrailAttributes, detail: String): TrailAttributes? {
    val value =
        when (detail) {
            SURFACE -> TrailAttributes(surfaces = trail.surfaces)
            SMOOTHNESS -> TrailAttributes(smoothness = trail.smoothness)
            SAC_SCALE -> TrailAttributes(sacScale = trail.sacScale)
            MTB_SCALE -> TrailAttributes(mtbScale = trail.mtbScale)
            MTB_SCALE_IMBA -> TrailAttributes(mtbScaleImba = trail.mtbScaleImba)
            MTB_SCALE_UPHILL -> TrailAttributes(mtbScaleUphill = trail.mtbScaleUphill)
            PISTE_DIFFICULTY -> TrailAttributes(pisteDifficulty = trail.pisteDifficulty)
            PISTE_GROOMING -> TrailAttributes(pisteGrooming = trail.pisteGrooming)
            TRAIL_CLASS -> TrailAttributes(trailClass = trail.trailClass)
            DIFFICULTY -> TrailAttributes(difficulty = trail.difficulty)
            VISIBILITY -> TrailAttributes(visibility = trail.visibility)
            WIDTH -> TrailAttributes(widthCm = trail.widthCm?.let { widthKind(it) })
            GRADE -> TrailAttributes(gradePercent = trail.gradePercent)
            LIT -> TrailAttributes(lit = trail.lit)
            DOG -> TrailAttributes(dog = trail.dog)
            HORSE -> TrailAttributes(horse = trail.horse)
            WHEELCHAIR -> TrailAttributes(wheelchair = trail.wheelchair)
            SEASON ->
                TrailAttributes(
                    seasons = trail.seasons,
                    seasonal = trail.seasonal,
                    openFrom = trail.openFrom,
                    openUntil = trail.openUntil,
                )
            OPERATOR -> TrailAttributes(operator = trail.operator)
            WEBSITE -> TrailAttributes(website = trail.website)
            else -> return null
        }
    return value.takeUnless { it.isEmpty }
}

/** [trail] with [detail]'s fields replaced by [value]'s (cleared when [value] is null), leaving every other field and the sources. */
@Suppress("CyclomaticComplexMethod") // One fallback per field.
fun TrailDetail.replace(trail: TrailAttributes, detail: String, value: TrailAttributes?): TrailAttributes {
    val cleared = clear(trail, detail)
    val v = value ?: return cleared
    return cleared.copy(
        surfaces = v.surfaces ?: cleared.surfaces,
        smoothness = v.smoothness ?: cleared.smoothness,
        sacScale = v.sacScale ?: cleared.sacScale,
        mtbScale = v.mtbScale ?: cleared.mtbScale,
        mtbScaleImba = v.mtbScaleImba ?: cleared.mtbScaleImba,
        mtbScaleUphill = v.mtbScaleUphill ?: cleared.mtbScaleUphill,
        pisteDifficulty = v.pisteDifficulty ?: cleared.pisteDifficulty,
        pisteGrooming = v.pisteGrooming ?: cleared.pisteGrooming,
        trailClass = v.trailClass ?: cleared.trailClass,
        difficulty = v.difficulty ?: cleared.difficulty,
        visibility = v.visibility ?: cleared.visibility,
        widthCm = v.widthCm ?: cleared.widthCm,
        gradePercent = v.gradePercent ?: cleared.gradePercent,
        lit = v.lit ?: cleared.lit,
        dog = v.dog ?: cleared.dog,
        horse = v.horse ?: cleared.horse,
        wheelchair = v.wheelchair ?: cleared.wheelchair,
        seasons = v.seasons ?: cleared.seasons,
        seasonal = v.seasonal ?: cleared.seasonal,
        openFrom = v.openFrom ?: cleared.openFrom,
        openUntil = v.openUntil ?: cleared.openUntil,
        operator = v.operator ?: cleared.operator,
        website = v.website ?: cleared.website,
    )
}

@Suppress("CyclomaticComplexMethod")
private fun TrailDetail.clear(trail: TrailAttributes, detail: String): TrailAttributes =
    when (detail) {
        SURFACE -> trail.copy(surfaces = null)
        SMOOTHNESS -> trail.copy(smoothness = null)
        SAC_SCALE -> trail.copy(sacScale = null)
        MTB_SCALE -> trail.copy(mtbScale = null)
        MTB_SCALE_IMBA -> trail.copy(mtbScaleImba = null)
        MTB_SCALE_UPHILL -> trail.copy(mtbScaleUphill = null)
        PISTE_DIFFICULTY -> trail.copy(pisteDifficulty = null)
        PISTE_GROOMING -> trail.copy(pisteGrooming = null)
        TRAIL_CLASS -> trail.copy(trailClass = null)
        DIFFICULTY -> trail.copy(difficulty = null)
        VISIBILITY -> trail.copy(visibility = null)
        WIDTH -> trail.copy(widthCm = null)
        GRADE -> trail.copy(gradePercent = null)
        LIT -> trail.copy(lit = null)
        DOG -> trail.copy(dog = null)
        HORSE -> trail.copy(horse = null)
        WHEELCHAIR -> trail.copy(wheelchair = null)
        SEASON -> trail.copy(seasons = null, seasonal = null, openFrom = null, openUntil = null)
        OPERATOR -> trail.copy(operator = null)
        WEBSITE -> trail.copy(website = null)
        else -> trail
    }

/** The details [trail] holds a value for, in [all]'s order. */
fun TrailDetail.detailsOf(trail: TrailAttributes): List<String> = all.filter { valueOf(trail, it) != null }

/**
 * Whether [value] is a value a rider may suggest for [detail]: a [suggestable] detail, only its fields, each in its vocabulary, with one
 * surface at 100%, a width kind's stored value, and one form of season (open dates, seasons, or seasonal).
 */
fun TrailDetail.isSuggestion(detail: String, value: TrailAttributes): Boolean =
    detail in suggestable &&
        value.sources == null &&
        valueOf(value, detail)?.let { replace(value, detail, null).isEmpty && fits(detail, value) } == true

@Suppress("CyclomaticComplexMethod")
private fun TrailDetail.fits(detail: String, v: TrailAttributes): Boolean =
    when (detail) {
        SURFACE -> v.surfaces?.singleOrNull()?.let { it.percent == FULL && it.surface in TrailSurfaces.all } == true
        SMOOTHNESS -> v.smoothness in TrailSmoothness.all
        SAC_SCALE -> v.sacScale in TrailSacScale.all
        MTB_SCALE -> v.mtbScale in 0..TrailAttributes.MAX_MTB_SCALE
        MTB_SCALE_IMBA -> v.mtbScaleImba in 0..TrailAttributes.MAX_MTB_SCALE_IMBA
        MTB_SCALE_UPHILL -> v.mtbScaleUphill in 0..TrailAttributes.MAX_MTB_SCALE_UPHILL
        PISTE_DIFFICULTY -> v.pisteDifficulty in TrailPisteDifficulty.all
        PISTE_GROOMING -> v.pisteGrooming in TrailPisteGrooming.all
        DIFFICULTY -> v.difficulty in TrailDifficulty.all
        VISIBILITY -> v.visibility in TrailVisibility.all
        WIDTH -> v.widthCm in widthKinds
        LIT -> v.lit in TrailLit.all
        DOG -> v.dog in TrailDog.all
        HORSE -> v.horse in TrailHorse.all
        WHEELCHAIR -> v.wheelchair in TrailWheelchair.all
        SEASON -> isSeason(v)
        else -> false
    }

private fun TrailDetail.isSeason(v: TrailAttributes): Boolean {
    val dates = v.openFrom != null || v.openUntil != null
    val forms = listOf(dates, v.seasons != null, v.seasonal != null).count { it }
    return forms == 1 &&
        (!dates ||
            (v.openFrom?.let { TrailAttributes.isMonthDay(it) } == true && v.openUntil?.let { TrailAttributes.isMonthDay(it) } == true)) &&
        (v.seasons == null ||
            (v.seasons.isNotEmpty() && v.seasons.all { it in TrailSeason.all } && v.seasons.size == v.seasons.toSet().size)) &&
        (v.seasonal == null || v.seasonal)
}

private const val FULL = 100
