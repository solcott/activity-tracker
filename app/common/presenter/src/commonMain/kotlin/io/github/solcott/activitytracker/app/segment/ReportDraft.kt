package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.edit.PhotoDescriber
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.mentions.MentionComposer
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.segments.ReportPhoto
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState

/** A photo in a report sheet: what's posted ([photo]) and how it shows ([choice]), named by [key] in events. */
data class ReportPick(val key: String, val photo: ReportPhoto, val choice: ReportPhotoChoice) {
    /** This photo described as [alt] (feed/photo-descriptions): what's posted and what the sheet shows. */
    fun described(alt: String?): ReportPick =
        copy(
            photo =
                when (photo) {
                    is ReportPhoto.New -> photo.copy(alt = alt)
                    is ReportPhoto.Shared -> photo.copy(alt = alt)
                },
            choice = choice.copy(alt = alt),
        )

    companion object {
        /** A photo just [picked] on the device, posted as a new upload. */
        fun new(key: String, picked: PickedPhoto): ReportPick =
            ReportPick(
                key,
                ReportPhoto.New(picked.toNewPhoto(), picked.alt),
                ReportPhotoChoice(key, null, picked.alt, picked = picked.bytes),
            )
    }
}

/**
 * What a report sheet holds while the athlete writes it (a trail's, a crag's or a spot's): whether it's [open], the chosen [tags], the
 * [note], the [photos] (at most [maxImages]) and whether the photo picker is open ([adding]). The note may run past [maxNote] graphemes,
 * since nothing refuses typing: [noteFits] holds Post back and [noteCount] shows as an error instead.
 */
@Stable
@Suppress("LongParameterList") // The draft's fields and limits, made only by rememberReportDraft.
class ReportDraft
internal constructor(
    val note: TextFieldState,
    /** The [note]'s mentions (feed/mentions). */
    val mentions: MentionComposer,
    private val maxImages: Int,
    private val maxNote: Int,
    open: MutableState<Boolean>,
    tags: MutableState<Set<String>>,
    photos: MutableState<List<ReportPick>>,
    adding: MutableState<Boolean>,
    nextKey: MutableIntState,
) {
    var open by open
    var tags by tags
    var photos by photos
    var adding by adding
    private var nextKey by nextKey

    /** The photos' description sheet (feed/photo-descriptions). */
    val describer =
        PhotoDescriber({ this.photos.map { it.photo.alt } }) { index, alt ->
            this.photos = this.photos.mapIndexed { i, pick -> if (i == index) pick.described(alt) else pick }
        }

    /** Whether the note fits [maxNote] and its byte limit. */
    val noteFits: Boolean
        get() = TrailReportTexts.noteFits(note.text.toString(), maxNote)

    /** "82 / 300" under the note, against [maxNote]. */
    val noteCount: AppText
        get() = TrailReportTexts.noteCount(TrailReportTexts.noteLength(note.text.toString()), maxNote)

    /** Whether Post may send: something to report (a tag, a photo or [more], a host's own answer) and a note that fits. */
    fun postable(more: Boolean = false): Boolean = (tags.isNotEmpty() || photos.isNotEmpty() || more) && noteFits

    /** Adds [picked] photos as new ones, as many as there's room for. */
    fun addPicked(picked: List<PickedPhoto>) {
        val room = ReportPhotoChoice.room(photos.size, maxImages)
        photos = photos + picked.take(room).map { ReportPick.new("n${nextKey++}", it) }
    }

    fun removePhoto(key: String) {
        photos = photos.filterNot { it.key == key }
    }

    /** Closes the sheet and empties it. */
    fun reset() {
        open = false
        tags = emptySet()
        note.clearText()
        photos = emptyList()
        adding = false
    }
}

/** A [ReportDraft] kept while the screen is in its stack, taking at most [maxImages] photos and a note of [maxNote] graphemes. */
@Composable
fun rememberReportDraft(maxImages: Int, maxNote: Int, mentions: OwnTextMentions): ReportDraft {
    val note = rememberTextFieldState()
    val composer = mentions.composer(note)
    val open = rememberRetained { mutableStateOf(false) }
    val tags = rememberRetained { mutableStateOf<Set<String>>(emptySet()) }
    val photos = rememberRetained { mutableStateOf<List<ReportPick>>(emptyList()) }
    val adding = rememberRetained { mutableStateOf(false) }
    val nextKey = rememberRetained { mutableIntStateOf(0) }
    return remember(note, composer, maxImages, maxNote) {
        ReportDraft(note, composer, maxImages, maxNote, open, tags, photos, adding, nextKey)
    }
}
