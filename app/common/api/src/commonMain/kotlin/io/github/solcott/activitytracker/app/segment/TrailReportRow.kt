package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.moderation.BlockTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.moderation.BlurReason
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * One report as the list shows it: under the "Last 14 days" or "Older" heading ([current]), its [author] and [age], tags, note and photos;
 * the viewer's own ([own]) offers Delete, anyone else's Report and Block.
 */
@Immutable
data class TrailReportRow(
    val uri: String,
    val cid: String,
    val author: String,
    val authorDid: String,
    /** Who it is from's picture: the club's when it is [club]'s, else the author's. */
    val avatar: String?,
    val age: AppText,
    val tags: ImmutableList<AppText> = persistentListOf(),
    /** Its note, each mention in it a link. */
    val note: MentionText? = null,
    val photos: ImmutableList<PhotoThumb> = persistentListOf(),
    val current: Boolean = true,
    val own: Boolean = false,
    /** The organization it was posted for, while its author may post for it (segments/trail-reports); null for the author's own. */
    val club: String? = null,
    /** [club]'s DID, which gives its avatar's tone; its picture is then [avatar], drawn as a club's rounded square. */
    val clubDid: String? = null,
    /** A media label on the author, which blurs their [avatar] (moderation/labels); none for a club's picture. */
    val avatarBlur: BlurReason? = null,
) {
    val shownTags: List<AppText>
        get() = tags.toList()

    val shownPhotos: List<PhotoThumb>
        get() = photos.toList()

    val avatarBlurred: Boolean
        get() = avatarBlur != null

    /** The strip's title: who posted it and when ("Maya Chen · 2 days ago"). */
    val title: AppText
        get() = AppText.dotted(club?.let { AppText.named("trail_report_from_club", AppText.written(it)) } ?: AppText.written(author), age)

    /** The strip's summary: its tags and photo count ("Muddy, Downed tree · 2 photos"); null with neither. */
    val summary: AppText?
        get() = TrailReportTexts.summary(this)

    /** Block's confirmation, naming the report's author. */
    val blockTitle: AppText
        get() = BlockTexts.confirmTitle(AppText.written(author))
}
