package io.github.solcott.activitytracker.data.moderation

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.atproto.ReasonType

/**
 * What a report is about (`moderation/reports`). Its [author] is who the app offers to block afterwards. [isPublic] is false for a subject
 * stored in a tier space (its view's visibility or a comment's audience), which moderators open only while it's under review, each look
 * recorded (moderation/private-subjects), so the sent sheet says so.
 */
@Immutable
sealed interface ReportTarget {
    val author: Did
    val isPublic: Boolean

    /** An activity, by the URI and CID its view carries. */
    data class Activity(val uri: AtUri, val cid: Cid, override val author: Did, override val isPublic: Boolean = true) : ReportTarget

    /** One photo of an activity: labels can't name a photo, so the report names the activity and the note says which. */
    data class Photo(val activity: Activity, val position: Int) : ReportTarget {
        override val author: Did
            get() = activity.author

        override val isPublic: Boolean
            get() = activity.isPublic
    }

    data class Comment(val uri: AtUri, val cid: Cid, override val author: Did, override val isPublic: Boolean = true) : ReportTarget

    /** A post (feed/posts), by the URI and CID its view carries: the post itself, not the proposal it shares. */
    data class Post(val uri: AtUri, val cid: Cid, override val author: Did, override val isPublic: Boolean = true) : ReportTarget

    /** A trail report (segments/trail-reports) or a crag's or spot's (sites/crags), by the URI and CID its view carries. */
    data class TrailReport(val uri: AtUri, val cid: Cid, override val author: Did) : ReportTarget {
        /** Reports are public records. */
        override val isPublic: Boolean
            get() = true
    }

    /** One photo of such a report: the moderation report names the whole of it and the note says which photo. */
    data class TrailPhoto(val report: TrailReport, val position: Int) : ReportTarget {
        override val author: Did
            get() = report.author

        override val isPublic: Boolean
            get() = true
    }

    /** A club's thread (clubs/club-discussions), by the repo-style URI and CID its view carries: club members only see it. */
    data class ClubThread(val uri: AtUri, val cid: Cid, override val author: Did) : ReportTarget {
        override val isPublic: Boolean
            get() = false
    }

    data class Account(val did: Did) : ReportTarget {
        override val author: Did
            get() = did

        override val isPublic: Boolean
            get() = true
    }
}

/** The report sheet's reasons, each sent as its `com.atproto.moderation.defs#reasonType`. */
enum class ReportReason(val reasonType: String) {
    SPAM(ReasonType.SPAM),
    SEXUAL(ReasonType.SEXUAL),
    VIOLENCE(ReasonType.VIOLATION),
    HARASSMENT(ReasonType.RUDE),
    MISLEADING(ReasonType.MISLEADING),
    OTHER(ReasonType.OTHER);

    /** "Other" says nothing on its own, so it needs a note. */
    val requiresNote: Boolean
        get() = this == OTHER
}
