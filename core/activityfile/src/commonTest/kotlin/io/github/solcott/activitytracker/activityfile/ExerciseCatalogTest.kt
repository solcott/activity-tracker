package io.github.solcott.activitytracker.activityfile

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ExerciseCatalogTest {
    @Test
    fun everyEntryMapsBackToItsFitNumber() {
        assertTrue(ExerciseCatalog.exercises.size > 1_000)
        ExerciseCatalog.exercises.forEach { assertNotNull(FitExercises.exercise(it.category, it.exercise!!), "$it") }
        ExerciseCatalog.categories.forEach {
            assertEquals(null, it.exercise)
            assertNotNull(FitExercises.category(it.category), "$it")
        }
        assertEquals(ExerciseCatalog.exercises.size, ExerciseCatalog.exercises.distinct().size)
    }

    @Test
    fun aWeightedTwinIsLeftOutForItsPlainForm() {
        val listed = ExerciseCatalog.exercises.groupBy({ it.category }, { it.exercise!! })
        val left =
            FitExercises.categories.flatMap { category ->
                FitExercises.exercises(category).filter { it !in listed[category].orEmpty() }.map { category to it }
            }
        assertTrue(left.size > 100)
        left.forEach { (category, token) ->
            val plain = token.split('_').filterNot { it == "weighted" }.joinToString("")
            assertTrue(listed.getValue(category).any { it.replace("_", "") == plain }, "$category/$token has no plain form listed")
        }
        val sitUps = listed.getValue("sit_up")
        assertTrue("butterfly_sit_up" in sitUps)
        assertFalse(sitUps.any { it.startsWith("weighted_butterfly") }, "spelled apart in the profile, and still a twin")
    }

    @Test
    fun aWeightedExerciseWithNoPlainFormIsListed() {
        val plain = ExerciseCatalog.exercises.filter { "weighted" in it.exercise!!.split('_') }
        plain.forEach { assertTrue(FitExercises.exercise(it.category, it.exercise!!) != null) }
        assertEquals(1, ExerciseCatalog.exercises.count { it == CatalogExercise("squat", "barbell_back_squat") })
    }
}
