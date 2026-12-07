package io.github.solcott.activitytracker.lexicon.app

/** Tags describing the trail's surface, which may lead a summary by riders. */
val TrailCondition.surface: List<String>
    get() = SURFACE

/** Tags for what is on the trail. */
val TrailCondition.onTrail: List<String>
    get() = ON_TRAIL

/** [tags]' known values, each once, in [TrailCondition.all]'s order. */
fun TrailCondition.known(tags: Collection<String>): List<String> = all.filter { it in tags }

private val SURFACE = with(TrailCondition) { listOf(DRY, TACKY, WET, MUDDY, SNOW, ICE) }
private val ON_TRAIL = with(TrailCondition) { listOf(DOWNED_TREE, OVERGROWN, WASHED_OUT, CLOSED) }
