package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlin.time.Instant

/** Lone Peak Runners' club goals, as the fake AppView serves them (goals/club-goals). */
object TestClubGoals {
    fun goal(rkey: String = "3kclubdec", status: String = ClubGoalStatus.IN_PROGRESS) =
        ClubGoalView(
            uri = AtUri.of(Did("did:plc:lonepeak"), Nsid.CLUB_GOAL, rkey),
            cid = Cid("bafyclub$rkey"),
            club =
                ClubViewBasic(
                    did = Did("did:plc:lonepeak"),
                    handle = Handle("lonepeak.test"),
                    displayName = "Lone Peak Runners",
                    sports = listOf("run"),
                    kind = ClubKind.CLUB,
                    joinPolicy = JoinPolicy.OPEN,
                    visibility = ClubVisibility.PUBLIC,
                    memberCount = 12,
                    access = ClubAccess.FULL,
                ),
            record =
                ClubGoalRecord(
                    "10,000 km in December",
                    measure = ClubGoalMeasure.DISTANCE,
                    target = 10_000_000,
                    start = "2026-12-01",
                    end = "2026-12-31",
                    createdAt = Instant.parse("2026-11-28T08:00:00Z"),
                ),
            status = status,
            period =
                GoalPeriodView("2026-12-01", end = "2026-12-31", target = 10_000_000, value = 3_920_000, outcome = GoalOutcome.IN_PROGRESS),
            viewer = ClubGoalViewerState(listed = true),
        )
}
