package io.github.solcott.activitytracker.data.feed

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import kotlin.time.Instant

/**
 * A comment the viewer sent this session that the AppView doesn't list yet. Not a [CommentView]: the client can't compute its CID, so it
 * can't be replied to until the AppView lists it. A reply's [root] is its thread's top-level comment, and [facets] are its mentions, as
 * written (feed/mentions).
 */
@Immutable
data class SentComment(
    val uri: AtUri,
    val author: ProfileViewBasic,
    val text: String,
    val createdAt: Instant,
    val root: AtUri? = null,
    val facets: List<RichTextFacet>? = null,
)
