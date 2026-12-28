package io.github.solcott.activitytracker.activityfile

import androidx.compose.runtime.Immutable

/** One of the FIT profile's exercises, or a whole [category] when [exercise] is null, both as a stored set's tokens ("bench_press"). */
@Immutable data class CatalogExercise(val category: String, val exercise: String? = null)

/**
 * The FIT profile's exercises as an athlete picks one for a set (feed/set-editor). The profile lists many both plain and weighted
 * ("sit_up", "weighted_sit_up"); only the plain one is here, since a set's weight says the rest. A recorded weighted token stays as it is.
 */
object ExerciseCatalog {
    private const val WEIGHTED = "weighted"

    /** Every exercise, without the weighted twins, in the profile's order. */
    val exercises: List<CatalogExercise> by lazy {
        FitExercises.categories.flatMap { category ->
            val tokens = FitExercises.exercises(category)
            val plain = tokens.map(::joined).toSet()
            tokens.filter { twinKey(it) !in plain }.map { CatalogExercise(category, it) }
        }
    }

    /** Every category, for a set logged by category alone. */
    val categories: List<CatalogExercise> by lazy { FitExercises.categories.map { CatalogExercise(it) } }

    /** What weighted [token]'s plain form would be, [joined]; null for a token that isn't weighted. */
    private fun twinKey(token: String): String? {
        val words = token.split('_')
        return if (WEIGHTED in words) words.filterNot { it == WEIGHTED }.joinToString("") else null
    }

    // Compared without the breaks between words: the profile spells some twins apart ("butterflySitUp", "weightedButterflySitup").
    private fun joined(token: String): String = token.replace("_", "")
}
