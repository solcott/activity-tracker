package io.github.solcott.activitytracker.app.profile

/** The tab a page offering these shows: the one [chosen], or the first when the page has no such tab (a brand's Posts alone). */
internal fun List<ProfileTabOption>.shown(chosen: ProfileTab): ProfileTab = firstOrNull { it.tab == chosen }?.tab ?: first().tab
