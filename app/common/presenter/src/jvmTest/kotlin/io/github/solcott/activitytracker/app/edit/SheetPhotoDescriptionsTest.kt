package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import io.github.solcott.activitytracker.app.club.StatusPhoto
import io.github.solcott.activitytracker.app.club.TrailStatusDraft
import io.github.solcott.activitytracker.app.club.TrailStatusEvent
import io.github.solcott.activitytracker.app.mentions.MentionComposer
import io.github.solcott.activitytracker.app.segment.ReportDraft
import io.github.solcott.activitytracker.app.segment.ReportPick
import io.github.solcott.activitytracker.data.segments.ReportPhoto
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.TimeZone
import kotlinx.io.bytestring.ByteString

/** feed/photo-descriptions: the report and trail status sheets describe their photos, and what they post carries it. */
class SheetPhotoDescriptionsTest {
    private val described = PickedPhoto(ByteString(byteArrayOf(1)), "image/webp", 4, 3, alt = "Mud at the bridge")
    private val bare = PickedPhoto(ByteString(byteArrayOf(2)), "image/webp", 4, 3)
    private val reminder = PhotoReminder(on = true) {}

    private fun reportDraft(): ReportDraft {
        val note = textFieldStateOf()
        return ReportDraft(
            note = note,
            mentions = MentionComposer(note),
            maxImages = 4,
            maxNote = 300,
            open = mutableStateOf(true),
            tags = mutableStateOf(emptySet()),
            photos = mutableStateOf<List<ReportPick>>(emptyList()),
            adding = mutableStateOf(false),
            nextKey = mutableIntStateOf(0),
        )
    }

    private fun statusDraft() =
        TrailStatusDraft(
            notice = textFieldStateOf(),
            zone = TimeZone.UTC,
            open = mutableStateOf(true),
            closed = mutableStateOf(null),
            reopensOn = mutableStateOf(null),
            tags = mutableStateOf(emptySet()),
            photos = mutableStateOf<List<StatusPhoto>>(emptyList()),
            nextKey = mutableIntStateOf(0),
            needsClubSignIn = mutableStateOf(false),
            error = mutableStateOf(null),
        )

    private fun PhotoDescriber.describe(index: Int, text: String) {
        onEvent(PhotoDescriptionsEvent.Open(index))
        field.setTextAndPlaceCursorAtEnd(text)
        onEvent(PhotoDescriptionsEvent.Done)
    }

    @Test
    fun aReportsPhotosAreDescribedAndPostedWithIt() {
        val draft = reportDraft()
        draft.addPicked(listOf(described, bare))
        assertEquals(listOf(true, false), draft.describer.state(reminder).described)
        assertEquals(1, draft.describer.state(reminder).undescribed)

        draft.describer.describe(1, " Washed-out rut ")
        assertEquals(0, draft.describer.state(reminder).undescribed)
        assertEquals(listOf("Mud at the bridge", "Washed-out rut"), draft.photos.map { (it.photo as ReportPhoto.New).alt })
        assertEquals(listOf("Mud at the bridge", "Washed-out rut"), draft.photos.map { it.choice.alt }, "the strip's labels follow")

        draft.describer.describe(0, "   ")
        assertEquals(null, draft.photos.first().photo.alt, "a blank description clears it")
    }

    @Test
    fun aTrailStatusPhotosAreDescribedAndPostedWithIt() {
        val draft = statusDraft()
        draft.onEvent(TrailStatusEvent.AddPicked(listOf(bare, described)))
        assertEquals(listOf(false, true), draft.describer.state(reminder).described)

        draft.describer.describe(0, "Gate closed at the trailhead")
        assertEquals(0, draft.describer.state(reminder).undescribed)
        assertEquals(listOf("Gate closed at the trailhead", "Mud at the bridge"), draft.photoChoices.map { it.alt })
        assertEquals(
            listOf("Gate closed at the trailhead", "Mud at the bridge"),
            draft.update(subjects = emptyList(), conditions = emptyList()).photos.map { it.alt },
        )
    }
}
