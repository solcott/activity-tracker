package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity

/** Which activities can take another (feed/combined-activities): the rule the activity page's menu and Edit's recording rows both ask. */
object CombineRules {
    /**
     * Whether another of the athlete's activities can be combined with [activity]: not when it's a member of a combined activity (combine
     * with that one instead), nor when it's a combined activity already holding [CombinedActivity.MAX_MEMBERS].
     */
    fun canCombine(activity: ActivityView): Boolean =
        activity.combinedInto == null && activity.record.combined?.members.orEmpty().size < CombinedActivity.MAX_MEMBERS
}
