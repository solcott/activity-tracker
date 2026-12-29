package io.github.solcott.activitytracker.detekt

import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider

/** The `activitytracker` rule set, configured in `config/detekt/detekt.yml`. */
class ActivityTrackerRuleSetProvider : RuleSetProvider {
    override val ruleSetId = RuleSetId("activitytracker")

    override fun instance() =
        RuleSet(
            ruleSetId,
            listOf(
                ::UseTextFieldState,
                ::UseAppTextFieldState,
                ::UseSingleFlight,
                ::UseAdaptiveComponents,
                ::NoCardSurface,
                ::NoSystemClockInUi,
                ::NoSaveInTopBar,
                ::NoPairInApi,
                ::NoDirectPdsWrites,
                ::NameGeneratedLexiconArguments,
                ::NoListRemoveFirstLast,
                ::UseRunSuspendCatching,
                ::ShowHandlesNotDids,
                ::UseTestH2,
            ),
        )
}
