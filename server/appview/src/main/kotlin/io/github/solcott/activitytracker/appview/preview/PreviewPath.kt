package io.github.solcott.activitytracker.appview.preview

/**
 * The shareable paths a link preview answers (feed/link-previews, ui/deep-links): the shapes `AppLinkRoutes` writes for a profile, an
 * activity, a post, a segment and a trail. Parsed here rather than with `:app-links`, which depends on Circuit and every feature's `-api`;
 * `PreviewPathsTest` and `:app-links`' own tests pin the same shapes.
 */
internal sealed interface PreviewPath {
    /** `/profile/{actor}`, the actor a handle or a DID. */
    data class Profile(val actor: String) : PreviewPath

    /** `/profile/{actor}/activity/{rkey}`. */
    data class Activity(val actor: String, val rkey: String) : PreviewPath

    /** `/profile/{actor}/post/{rkey}`. */
    data class Post(val actor: String, val rkey: String) : PreviewPath

    /** `/segment/{did}/{rkey}`. */
    data class Segment(val did: String, val rkey: String) : PreviewPath

    /** `/trail/{actor}/{rkey}`, the actor a handle or a DID (profile/signed-out-profile's sibling, segments/signed-out-segment-pages). */
    data class Trail(val actor: String, val rkey: String) : PreviewPath

    companion object {
        private const val ACTOR = "([A-Za-z0-9._:%-]{1,253})"
        private const val DID = "(did:[A-Za-z0-9._:%-]{1,249})"
        private const val RKEY = "([A-Za-z0-9._:~-]{1,512})"
        private val PROFILE = Regex("profile/$ACTOR")
        private val ACTIVITY = Regex("profile/$ACTOR/activity/$RKEY")
        private val POST = Regex("profile/$ACTOR/post/$RKEY")
        private val SEGMENT = Regex("segment/$DID/$RKEY")
        private val TRAIL = Regex("trail/$ACTOR/$RKEY")

        /** [path] as one of the five kinds, or null for any other path. */
        fun parse(path: String): PreviewPath? {
            val trimmed = path.trimEnd('/').removePrefix("/")
            fun groups(shape: Regex) = shape.matchEntire(trimmed)?.groupValues
            return groups(PROFILE)?.let { Profile(it[1]) }
                ?: groups(ACTIVITY)?.let { Activity(it[1], it[2]) }
                ?: groups(POST)?.let { Post(it[1], it[2]) }
                ?: groups(SEGMENT)?.let { Segment(it[1], it[2]) }
                ?: groups(TRAIL)?.let { Trail(it[1], it[2]) }
        }
    }
}
