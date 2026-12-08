package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** An edit form's save bar lines (ui/card-pages "The bar names an edit's changes"). */
class ChangeTextsTest {
    private val photo = AppText.written("Photo")
    private val name = AppText.written("Display name")
    private val bio = AppText.written("Bio")
    private val location = AppText.written("Location")
    private val sports = AppText.written("Sports")

    @Test
    fun theTitleCountsTheChanges() {
        assertEquals(AppText.named("edit_no_changes"), ChangeTexts.title(0))
        assertEquals(AppText.count("edit_changes", 2), ChangeTexts.title(2))
    }

    @Test
    fun noNamesSayThereIsNothingToSave() {
        assertEquals(AppText.named("edit_nothing_to_save"), ChangeTexts.line(emptyList()))
    }

    @Test
    fun oneAndThreeNamesAreListedWhole() {
        assertEquals(photo, ChangeTexts.line(listOf(photo)))
        assertEquals(AppText.joined(listOf(photo, name, bio)), ChangeTexts.line(listOf(photo, name, bio)))
    }

    @Test
    fun pastThreeTheRestAreCounted() {
        val shown = checkNotNull(AppText.joined(listOf(photo, name, bio)))
        assertEquals(
            AppText.Plural("edit_changes_and_more", 2, persistentListOf(shown, AppText.whole(2))),
            ChangeTexts.line(listOf(photo, name, bio, location, sports)),
        )
    }
}
