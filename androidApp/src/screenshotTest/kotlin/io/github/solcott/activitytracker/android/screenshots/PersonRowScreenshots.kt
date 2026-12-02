package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.people.RowFollow
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PersonFollowButton
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import kotlinx.collections.immutable.persistentSetOf

/** The shared person row (DESIGN.md, Person row): badges, sports, the activity line and each follow action, in a card of rows. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun PersonRows() {
    val follows = RowFollows(viewer = Fixed.ALICE, pending = persistentSetOf(People.stranger.did))
    ComponentPreview {
        val now = LocalClock.current.now()
        val units = LocalUnitSystem.current
        AppStripCard {
            listOf(People.mutual, People.follower, People.requested, People.stranger).forEachIndexed { index, account ->
                if (index > 0) AppStripDivider()
                PersonRow(
                    account,
                    onClick = {},
                    badge = PeopleTexts.badge(account, Fixed.ALICE),
                    activity = PeopleTexts.latestActivity(account, now, units),
                ) {
                    PersonFollowButton(account, follows)
                }
            }
        }
        AppStripCard { PersonRow(People.quiet, onClick = {}) { PersonFollowButton(RowFollow.Follow, pending = false, onClick = {}) } }
    }
}
