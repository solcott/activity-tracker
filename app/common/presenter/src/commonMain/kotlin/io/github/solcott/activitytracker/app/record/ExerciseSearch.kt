package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.activityfile.CatalogExercise
import io.github.solcott.activitytracker.activityfile.ExerciseCatalog
import io.github.solcott.activitytracker.app.detail.LapTableTexts
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.text.searchKey
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The exercise list's own parts (feed/set-editor): every exercise by name, and the search over them and the categories. */
internal object ExerciseSearch {
    /** How many of the athlete's recent exercises the list starts with. */
    private const val MAX_RECENT = 8

    val all: ImmutableList<ExerciseChoice> by lazy { ExerciseCatalog.exercises.map { it.choice() }.sortedBy(::plainName).toImmutableList() }

    private val searched: List<Searched> by lazy { (ExerciseCatalog.categories.map { it.choice() } + all).map(::Searched) }

    /**
     * The categories and exercises [query] finds: every word of it starts one of the name's ("over press" finds Overhead press), or its
     * letters run through the name ("pushup"). Names that start with it come first, categories before exercises.
     */
    fun results(query: String): ImmutableList<ExerciseChoice> {
        val words = wordsOf(query)
        if (words.isEmpty()) return emptyList<ExerciseChoice>().toImmutableList()
        return searched
            .filter { it.matches(words) }
            .sortedBy { !it.joined.startsWith(words.joinToString("")) }
            .map { it.choice }
            .toImmutableList()
    }

    private fun CatalogExercise.choice() = ExerciseChoice(category, exercise)

    /** The exercises of [sets]' activities, newest first, each once. */
    fun recent(sets: List<ExerciseChoice>): ImmutableList<ExerciseChoice> =
        sets
            .filter { it.category != null || it.exercise != null }
            .distinctBy { it.exercise ?: it.category }
            .take(MAX_RECENT)
            .toImmutableList()

    private fun plainName(choice: ExerciseChoice): String = LapTableTexts.readableToken((choice.exercise ?: choice.category).orEmpty())

    private fun wordsOf(text: String): List<String> = searchKey(text).split(NOT_WORD).filter { it.isNotEmpty() }

    private class Searched(val choice: ExerciseChoice) {
        private val words = wordsOf(plainName(choice))
        val joined = words.joinToString("")

        fun matches(query: List<String>): Boolean =
            query.all { typed -> words.any { it.startsWith(typed) || it.startsWith(singular(typed)) } } ||
                joined.contains(singular(query.joinToString("")))

        // "Squats" finds Squat; a word that's all it has, or ends in a double s ("press"), stays.
        private fun singular(word: String): String =
            if (word.length > 2 && word.endsWith('s') && !word.endsWith("ss")) word.dropLast(1) else word
    }

    private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
}

/** The exercises of the athlete's own activities this device holds, latest first (feed/set-editor); never throws. */
suspend fun FeedRepository.recentExercises(): ImmutableList<ExerciseChoice> =
    ExerciseSearch.recent(
        localOwnActivitiesInRange(Instant.DISTANT_PAST, Instant.DISTANT_FUTURE)
            .sortedByDescending { it.record.startedAt }
            .flatMap { own -> own.record.setPreview.orEmpty().map { ExerciseChoice(it.category, it.exercise) } },
    )
