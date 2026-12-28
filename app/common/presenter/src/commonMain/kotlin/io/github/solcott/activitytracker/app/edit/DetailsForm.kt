package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.activitylist.CardPreviews
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.mentions.MentionComposer
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.data.activity.MediaEdit
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.cid
import io.github.solcott.activitytracker.data.activity.photoCid
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** The [ActivityDetailsFields] a presenter owns: [seed] it with what the activity has, then read back what the athlete changed. */
@Stable
class DetailsForm
internal constructor(
    val description: TextFieldState = textFieldStateOf(),
    /** The [description]'s mentions (feed/mentions). */
    val mentions: MentionComposer = MentionComposer(description),
) {
    val diveSite = textFieldStateOf()
    var media: PersistentList<EditMedia> by mutableStateOf(persistentListOf())
        private set

    /** What the feed card shows (feed/feed-cards): a [CardPreview] token, or null for automatic. */
    var cardPreview: String? by mutableStateOf(null)
        private set

    /** What the activity has for its feed card's previews; null until [seedPreview], when no choice shows. */
    private var previewSource: ActivityRecord? by mutableStateOf(null)

    /** A climb's ticks, which its routes picture is drawn from; null before it's saved, when it has none. */
    private var previewTicks: TickSummary? by mutableStateOf(null)

    private var seeded by mutableStateOf(Seed(null, "", persistentListOf(), null))

    fun seed(description: FacetedText?, diveSite: String?, media: List<EditMedia> = emptyList()) {
        mentions.fill(description)
        this.diveSite.setTextAndPlaceCursorAtEnd(diveSite.orEmpty())
        this.media = media.toPersistentList()
        // A new activity's choice starts over; what it's offered for is [seedPreview]'s or [previewFrom]'s.
        cardPreview = null
        seeded = Seed(description, diveSite.orEmpty(), this.media, cardPreview)
    }

    /**
     * Offers the choice of its picture (feed/effort-pictures) for an activity with [record]'s data and [ticks], starting at [chosen]. Call
     * after [seed], which it doesn't count as a change.
     */
    fun seedPreview(record: ActivityRecord, chosen: String?, ticks: TickSummary? = null) {
        previewSource = record
        previewTicks = ticks
        cardPreview = chosen
        seeded = seeded.copy(cardPreview = chosen)
    }

    /**
     * Offers the choice for [record]'s previews (feed/feed-cards) as the activity changes before it's saved (an import's type or trim),
     * keeping what the athlete chose and not counting as a change; null offers none.
     */
    fun previewFrom(record: ActivityRecord?) {
        previewSource = record
    }

    /** The photos' description sheet (feed/photo-descriptions); a new description is a change like any other. */
    val describer = PhotoDescriber({ media.map(EditMedia::alt) }, ::describe)

    /**
     * The form's state; [isDive] shows the dive site, [reminder] says whether photos with no description are pointed out, and [picker] is
     * what the description shows of its [mentions].
     */
    fun fields(
        isDive: Boolean,
        reminder: PhotoReminder = PhotoReminder.Off,
        picker: MentionPickerState = MentionPickerState(),
    ): ActivityDetailsFields =
        ActivityDetailsFields(
            description,
            diveSite.takeIf { isDive },
            media,
            ActivityRecord.MAX_MEDIA,
            ::onEvent,
            cardPreviewField(),
            describer.state(reminder),
            picker,
        )

    /** Describes the photo at [index] (feed/photo-descriptions); [alt] is stored as given. */
    fun describe(index: Int, alt: String?) {
        if (index in media.indices) media = media.replacingAt(index, media[index].described(alt))
    }

    private fun cardPreviewField(): CardPreviewField? {
        val options = previewSource?.let { CardPreviews.options(it, previewTicks) }.orEmpty()
        return if (options.isEmpty()) null else CardPreviewField(options.toImmutableList(), cardPreview)
    }

    /** The choice to save: [cardPreview] when it's none or the activity has something for it, else automatic. */
    fun savedCardPreview(): String? = cardPreview?.takeIf { chosen ->
        val source = previewSource
        chosen == CardPreview.NONE || source == null || chosen in CardPreviews.available(source, previewTicks)
    }

    /** The athlete changed something since [seed]. */
    val isChanged: Boolean
        get() = descriptionChanged || diveSiteChanged || photosChanged

    /** The description or whom it mentions changed since [seed]. */
    val descriptionChanged: Boolean
        get() = description.text.toString() != seeded.description?.text.orEmpty() || mentions.draft != MentionText.of(seeded.description)

    /** The description to save, with its mentions: as it was when nothing in it changed. */
    fun writtenDescription(): FacetedText = mentions.savedOver(seeded.description)

    /** The dive site changed since [seed]. */
    val diveSiteChanged: Boolean
        get() = diveSite.text.toString() != seeded.diveSite

    /** The photos, or what the feed card shows, changed since [seed]. */
    val photosChanged: Boolean
        get() = media != seeded.media || cardPreview != seeded.cardPreview

    /** The media in order, for [io.github.solcott.activitytracker.data.activity.ActivityManager.edit]. */
    fun mediaEdits(): List<MediaEdit> = media.map {
        when (it) {
            is EditMedia.Existing -> MediaEdit.Keep(it.cid, it.alt)
            is EditMedia.Picked -> MediaEdit.Add(it.photo.toNewPhoto())
        }
    }

    /** The photos picked here, for a draft that has none yet. */
    fun newPhotos(): List<NewPhoto> = media.filterIsInstance<EditMedia.Picked>().map { it.photo.toNewPhoto() }

    fun onEvent(event: DetailsEvent) {
        when (event) {
            is DetailsEvent.PhotosPicked ->
                media = (media + event.photos.map(EditMedia::Picked)).take(ActivityRecord.MAX_MEDIA).toPersistentList()

            is DetailsEvent.RemoveMedia -> if (event.index in media.indices) media = media.removingAt(event.index)

            is DetailsEvent.ChooseCardPreview -> cardPreview = event.choice
        }
    }

    private data class Seed(val description: FacetedText?, val diveSite: String, val media: List<EditMedia>, val cardPreview: String?)
}

/**
 * A [DetailsForm] whose description takes [mentions] (feed/mentions), of the saved [activity] it is about; null for one not saved yet. It's
 * retained, so what the athlete wrote and picked is still there after another page was on top (record/manual-entry).
 */
@Composable
fun rememberDetailsForm(mentions: OwnTextMentions, activity: AtUri? = null): DetailsForm {
    val form = rememberRetained(activity) { DetailsForm() }
    mentions.follow(form.mentions, activity)
    return form
}

/** A photo the athlete picked, as the bytes a repository uploads. */
fun PickedPhoto.toNewPhoto(): NewPhoto = NewPhoto(bytes.toByteArray(), mimeType, width, height, alt)

/** [activity]'s photos as the form shows them: each from its view, named by the CID its record holds. */
fun existingMedia(activity: ActivityView): List<EditMedia> {
    val views = activity.media.orEmpty().filterIsInstance<ActivityMediaView.Image>()
    return activity.record.media.orEmpty().mapNotNull { media ->
        val cid = media.cid ?: return@mapNotNull null
        val view = views.firstOrNull { photoCid(it.fullsize) == cid } ?: return@mapNotNull null
        EditMedia.Existing(cid, MediaItem.Photo(view.fullsize, view.aspectRatio?.let { it.width.toFloat() / it.height }, view.alt))
    }
}
