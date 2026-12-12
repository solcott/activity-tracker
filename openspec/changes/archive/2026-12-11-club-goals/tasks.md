# Tasks

The chosen direction is option A, in `.impeccable/mocks/decision/club-goals-a.html`, with the shared screens in `club-goals-shared.html`. Both are working material and aren't committed. iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Lexicons

- [x] 1.1 Add `app.activitytracker.club.goal`, and add it to `space.club`'s `collections` (design.md decision 1). Verify: `./gradlew lintLexicons :core-lexicon:generateLexiconModels :core-lexicon:jvmTest --tests "*.LexiconMirrorTest"`.
- [x] 1.2 Add the `club` kind and `#club` (a `strongRef` to the club goal) to `goal.goal`, and an optional `clubGoal` to `goal.defs#goalView` (design.md decisions 2 and 5). Verify: `LexiconMirrorTest` passes.
- [x] 1.3 Add `club.defs#clubGoalView` and the `#clubGoalRider` entry, `club.getClubGoals` and `club.getClubGoal` (design.md decision 5). Verify: `LexiconMirrorTest` passes and the generated descriptors compile (`:core-lexicon:compileKotlinJvm`).
- [x] 1.4 Run the `lexicon-auditor` agent over `club.goal`, `space.club`, `goal.goal`, `goal.defs`, `club.defs`, `club.getClubGoals` and `club.getClubGoal`. Verify: no mismatches reported.

## 2. AppView indexing

- [x] 2.1 Add a Flyway migration with `club_goals` (including `target_at_end`) and `goals.club_goal_uri` with its index (design.md decision 7). Use the next free version after checking main (V117 today). Verify: `./gradlew :server-appview:test` passes on H2.
- [x] 2.2 Add `ClubGoalIndex`, which indexes `club.goal` only from the club's own copy of its club space and validates its fields. Freeze `target_at_end` once `end` has passed. Verify: indexer tests for the "Club goal" and "Goal in a member's copy" scenarios, a span over 366 days rejected, "other" with distance rejected, and "Target lowered after the span".
- [x] 2.3 Index `club_goal_uri` from club-kind `goal.goal` records in every tier. Verify: an indexer test where an Only me joined goal sets it, and deleting the goal clears it.

## 3. AppView serving

- [x] 3.1 Generalise `ClubStatsViews`' totals over a goal's `DayWindow`, with every-club-sport sums, and add a shared `paceDays` (design.md decision 3). Verify: tests for "A Followers ride counts", "An Only me ride", "Blocked member", "Ahead", "Over" and "Every club sport".
- [x] 3.2 Add `getClubGoals` and `getClubGoal`, following design.md decision 4's table:
  - riders paged with the viewer's own entry pinned;
  - `joined` and `riders` for members only;
  - the share only to the viewer;
  - the not-listed state.
  Verify: route tests for "Non-member of a Public club", "Non-member of a members-only club", "Own place", "You gave", "Not listed", and a Limited club refused.
- [x] 3.3 Fill `goalView.clubGoal` in `GoalViews` for the `club` kind, with the removed and not-member states. Leave it out for a viewer the table refuses, and never include the share for another viewer. Verify: route tests for "A follower outside the club", "Left the club", a deleted club goal, and "Target raised".
- [x] 3.4 Update `.agents/rules/privacy-model.md` (Clubs and Goals) and `appview.md`'s inventory for `club_goals` and `goals.club_goal_uri`, and point the KDoc at them. Verify: `scripts/check-agent-sync.sh` passes, and the entries say who each figure is served to.

## 4. Client data and words

- [x] 4.1 Add `ClubGoalRepository` to `:core-data-goals`. It reads both queries and writes, changes, ends and deletes `club.goal` through the club's group session, the way `ClubRepository` writes the profile (the group-session write itself is `ClubGoalWrites` in `:core-data-clubs`, since the group session is that domain's; owners' and admins' club space grant and the club sign-in scope gain `club.goal`). Verify: repository tests with `MockEngine` for each write, and that a moderator's call is never offered (the repository requires an owner or admin role).
- [x] 4.2 Join and leave through `GoalRepository`'s outbox (an Only me club-kind goal; one per club goal). Verify: repository tests for "Join from the club page" and "Leave the goal", and that a second join is refused.
- [x] 4.3 Add the club goal words to `GoalTexts`, with strings in `:ui-resources`:
  - "3,920 km · 1 day ahead";
  - "You gave 214 km";
  - "38 joined";
  - "This club goal was removed";
  - "You're no longer in this club";
  - "Missed · 9,400 of 10,000 km";
  - the kicker;
  - the Public and members-only who-sees lines.
  Also add the chart's accessible sentence. Run `generateIosResources`. Verify: common tests for each state, and a second `./gradlew generateIosResources` leaves no diff.

## 5. Goal screens

- [x] 5.1 Move the pace bar and the cumulative chart from the goals UI to `:app-common-ui` and `iosApp/iosApp/Design` (design.md decision 6). Verify: the goals screenshot references and iOS snapshots are unchanged.
- [x] 5.2 Add the Club card after Marks in `Goals*` and `GoalsView.swift`, with samples for one goal, not listed and removed. Verify: `GoalsUiTest` for "One club goal" and "A removed club goal", and updated Android screenshot references and iOS snapshots.
- [x] 5.3 Add From your clubs to the empty Goals page, with outlined Join. Verify: a presenter test for "A club goal to join" and updated screenshots and snapshots.
- [x] 5.4 Add club goals to the feed's goal tiles. Verify: a test for "A club goal's tile" and updated screenshots and snapshots.
- [x] 5.5 Add `ClubGoalScreen(uri)` in `feature/goals` with its presenter, UI, `ClubGoalView.swift`, `ScreenRegistry` entry, link route and `LinkSample`. Include the member, joined, non-member and runner menus. Verify: `ClubGoalPresenterTest` for "A member's page", leaving, and a non-member seeing no riders; a UI test; `LinkCoverageTest`; and screenshots and snapshots.
- [x] 5.6 Add `NewClubGoalScreen(club, uri?)` with its presenter, UI and `NewClubGoalView.swift`:
  - the history line;
  - the who-sees line by the club's visibility;
  - the save bar and Cancel's confirmation;
  - Change refused once a goal has ended.
  Verify: `NewClubGoalPresenterTest` for "December's distance", "Public club" and an ended goal, plus screenshots and snapshots.

## 6. Club page

- [x] 6.1 Add the club goal rows with Join or Joined to the This week card, in the club presenter, its UI and `ClubPage.swift`. Keep the card when only a goal has anything to show. Verify: club presenter tests for "A club goal in progress" and "Nothing this week", and screenshots and snapshots.
- [x] 6.2 Add the non-member goal card for Public clubs. Verify: a presenter test for "Visitor", and that a members-only club's non-member gets no card.
- [x] 6.3 Offer New club goal in the member menu and "Set a club goal" in the card to owners and admins only. Verify: presenter tests for "Admin with no goal" and "Moderator", `checkModuleBoundaries`, and screenshots and snapshots.

## 7. Finish

- [x] 7.1 Run `./gradlew check` and the iOS snapshot suites touched above. Verify: both pass.
- [x] 7.2 Walk the change on the local stack:
  - As alice, an admin of a Public club with bob as a member, set "100 km in December" for rides.
  - As bob, join it from the club page, then record a Followers ride and an Only me ride.
  - Confirm bob's Club card counts only the Followers ride in the club total and in his share, and that he sees the top riders.
  - As carol, signed in and not a member, confirm she sees the goal and total on the club page with no riders, no joined count and no Join.
  - Make the club members-only and confirm carol is refused.
  Verify: the walk's results are recorded in the Goals surface brief's finish review.
