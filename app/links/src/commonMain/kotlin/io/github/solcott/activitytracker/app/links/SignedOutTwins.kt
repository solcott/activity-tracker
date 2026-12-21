package io.github.solcott.activitytracker.app.links

import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.detail.SharedActivityScreen
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.post.SharedPostScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.SharedProfileScreen
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SharedPathScreen
import io.github.solcott.activitytracker.app.segment.SharedSegmentScreen

/**
 * The pages someone who isn't signed in may open (feed/signed-out-pages, profile/signed-out-profile, segments/signed-out-segment-pages):
 * each session screen's signed-out twin, which a link and a tap on a signed-out page both open in its place.
 */
object SignedOutTwins {
    /** [screen]'s signed-out twin, or null when only a session shows it. */
    fun of(screen: Screen): Screen? =
        when (screen) {
            is ActivityDetailScreen -> SharedActivityScreen(screen.uri)
            is PostPageScreen -> SharedPostScreen(screen.uri)
            is ProfileScreen -> SharedProfileScreen(screen.actor)
            is SegmentScreen -> SharedSegmentScreen(screen.uri)
            is PathScreen -> SharedPathScreen(screen.uri)
            else -> null
        }
}
