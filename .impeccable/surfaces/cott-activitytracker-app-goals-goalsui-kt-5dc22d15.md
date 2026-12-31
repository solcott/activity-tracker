---
version: 1
slug: "cott-activitytracker-app-goals-goalsui-kt-5dc22d15"
primary_target: "feature/goals/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/goals/GoalsUi.kt"
related_targets: ["feature/goals/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/goals/GoalUi.kt","feature/goals/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/goals/NewGoalUi.kt","iosApp/iosApp/Screens/GoalsView.swift","iosApp/iosApp/Screens/GoalView.swift","iosApp/iosApp/Screens/NewGoalView.swift"]
---

# Goals page, a goal's page, new goal, pause goals, feed tiles and the profile card

Mode: Operate. Audience: an athlete checking where they stand this week, on a phone after an activity or on a wide screen planning the next one; followers who see a widened goal on a profile. Job: know at a glance what's left this week, how the longer goals and the next event stand against an even pace, and set, change, skip or pause a goal through one form with Save at thumb height. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every behaviour in `goals/goal-records`, `goals/goal-progress`, `goals/goal-pauses`, `goals/goals-page` and the profile's Goals card; goals start Only me and progress shown to others counts only what they may see; OpenSpec change `add-goals`.

## Direction contract

THESIS: Goals read as what's left now, then the long view: the page opens on this week's one sentence and its days, and the longer goals each carry their own cumulative chart against an even pace; it refuses the category's grid of identical progress rings that say nothing about pace or history.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, kickers in small caps muted, one headline sentence per card, the week strip in ink, progress bars in the chart's violet with an ink tick at even pace, history bars violet for met, grey for missed, hatched for skipped, flat for paused, a dashed ink pace line with a Today rule, audience marks ink muted, summary strips with one ink-muted chevron, violet only on Add goal, links and the charts, never amber (kept for kudos), error red only on a failure.

STORY: The athlete opens Goals, reads "18 km and 1 run to go, 3 days left", sees which days counted and that they met 40 km six of the last eight weeks, scrolls to December's ride at "3 days ahead" on its chart and the marathon's build; they open the weekly goal, skip this week for travel, and the run of met weeks carries on.

FIRST VIEWPORT: Phone Goals page: bar with back and Add (+); large title Goals; the This week card: kicker "THIS WEEK · DEC 7–13", the sentence in headline size, the week strip, one row per weekly goal (name, value of target, bar with an even-pace tick), a tonal tile "Last 8 weeks · 40 km met 6 times" over eight bars; then the Distance & time card: "Ride 600 km in December", "248 km · 3 days ahead", its month chart with the dashed pace line and Today rule; Events below the fold. Phone goal page: kicker "RUN · EVERY WEEK", title "40 km a week", this week's figure and bar, the 12-week history chart with its legend, three figures, then the strips. New goal: Cancel and "New goal"; Kind strip; Goal card of fields with the history line; Who sees it on Only me; save bar "Run 40 km a week · Only me" with Add goal.

FORM: What's left now with a card per kind, option C of the fused round (the dealt lead "What's left now" for This week and the profile card, "A card per kind" for the body and the feed tiles, "The build-up" for the charts), locked 2026-12-10. seed:e2b1771c389d7520

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: the history chart and its headline are one reading: skipped and paused periods draw as their own marks and the headline counts only the periods that counted ("Met 7 of 9 counted · 2 skipped · 1 paused"), so a skip visibly keeps the run going. Motion grammar: the shared strip spring (`StripMotion`, iOS `stripMotion`) for every fold; Undo on a skip changes the row in place with no animation of its own; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/goals-page-v2.html` (column C), `goals-c-states.html`, `goals-c-pause.html`, and the feed and profile in `goals-shelves.html` and `goals-now.html`. They predate the split into four changes: their met marks, Marks and Club parts belong to `goal-met-marks`, `goal-marks` and `club-goals`.

Club goals (club-goals design round, 2026-12-11): option A, "a goal like your own", locked over B (your share leads, as a two-tone bar) and C (the club's own sentence leads). A club goal draws as a Distance & time goal does: club avatar, name, club and sport, total with pace, the cumulative chart against the dashed pace line, then a tonal "You gave 214 km" tile. On the club page it is a row in This week under a rule, with Join (filled, the card's one action) or Joined. A Public club shows non-members a goal card with no riders, no joined count and no Join. Its page has a kicker, the chart card with three figures (You gave, Riders counted, Joined), Top riders with the viewer's row pinned, and a footer on what counts. The empty page's From your clubs uses outlined Join. Mockups (not committed): `.impeccable/mocks/decision/club-goals-a.html`, `club-goals-shared.html`.

## Direction change, 2026-12-30 (OpenSpec change `bolder-goals`, planned, not built)

C, the filling panel, replaces the weekly rows, the ink week strip and the longer goals' charts on the Goals page, over A (a big number) and B (the week climbing to its target line). Locked by the user: "Filling panel". The contract above holds for the rest of the page.

- Each goal with a running total is a panel, edge to edge on a phone: name, 44sp figure, what's left, a pale violet fill as wide as the share done over a 6dp violet line at its foot, and ink notches at the top and foot for even pace.
- Met: solid violet, white words, a check. Set aside: an empty panel, Undo on a skipped one.
- Events and marks keep their rows. A goal's page opens on one taller panel, its chart under it.
- Sketches: `.impeccable/mocks/decision/goals-options.html` (column C) and `goals-panel.html` (refined).

## Finish review

VERDICT (2026-12-10): ship after fixes. Kept as built: the This week card (one sentence, the ink week strip, violet bars with an ink even-pace tick, history bars with skipped hatched and paused flat). Fixed after the review, on both platforms:
- The Goals page's month chart had never been drawn (the sample had no running total); it is now in the samples and reviewed, and a row whose chart is loading keeps the chart's height.
- A goal's page with no finished period said nothing in an empty band; it now says when the first one ends.
- This week kept no sentence when every weekly goal was paused or skipped; it now says why ("Paused until Dec 24").
- The history headline wrapped as one run-on; it is "Met 7 of 9 counted" over a muted line of the rest. A skipped period is never shorter than 12% of the chart, set-aside periods show what was done in them, and dates drop this year.
- The goal page's figures are stat blocks (Numbers Lead), its period section is named for the period ("This week · Dec 7–13"), and Compose's bar shows the title only once the page's own has scrolled away.
- Missed and current bars stay apart at 3:1 on a night card; the Last 8 weeks bars sit on the tile tone.
- New goal's fields are a card on Compose, and an incomplete form says why in the save bar alone, never in red.
- Feed tiles are labelled with the goal's name, and the iOS row shows the next tile's edge.
- Pause goals lists events unavailable with why, a one-span goal says pausing doesn't move its end, and the list says what a paused period counts as.
Declined with reason: End this goal stays a red outlined button, as DESIGN.md's Destructive rule draws Block, Leave and Discard app-wide (its confirmation is the destructive dialog); the goal page keeps its kicker, which this contract and DESIGN.md's page heads ask for.
Open: the marathon's build chart on the Events card (STORY, and goals-page's "chart of the sport's distance since the goal was set against the pace to its build") isn't built; it needs the AppView to serve an event's running total and a defined build target.

Privacy walk (8.1, 2026-12-10, local stack, iOS app on iPhone 17):
- As alice: added "Run 10 mi a week" (Only me) and "Run 20 mi a week" (Followers); this week she has a 3.74 mi Followers run (Dec 9) and a 3.0 mi Only me run (Dec 10). Her profile shows both goals at 7 of their targets, counting both runs.
- As bob: followed alice, opened her profile. Its Goals shelf shows only "Run 20 mi a week", 4 of 20 mi; All goals shows the same single row ("16 mi to go, 3 days left"). The Only me goal and the Only me run's distance are absent from both. Bob's week strip marked no days, since counted days are served to the athlete alone, which read as nothing done; This week now shows the strip only on the athlete's own page (`GoalsState.showsWeekStrip`, both platforms).
- Found on the way, outside goals: a manual entry carried no UTC offset, so the AppView dated a 6:46 PM entry by UTC's next day and a goal left it out until that day. `manualDraft` now writes the device's offset at the entry's start, as a recording does (`ManualActivityPresenterTest.anEntryCarriesTheDevicesUtcOffsetAtItsStart`). The AppView also syncs tier spaces only with `APPVIEW_SIGNING_KEY`, from `docker/.env`, which a worktree lacks until copied.

Met marks walk (goal-met-marks 7.2, 2026-12-11, local stack, web app):
- As alice: turned on "Say when it's met" on "Run 10 mi a week" (Only me) from its page; it saved at once and the AppView indexed it. With 7 of 10 mi, no mark was derived. A 4 mi Public run on Friday took her past 10: the AppView derived one mark (week of Dec 7, the Friday run, volume, distance, week), the run's logbook said "Weekly distance goal met", and This week showed "Friday's run said so" under the met goal with the line ending "The goal and its numbers stay Only me.", which opens the run. "Run 20 mi a week" (switch off) got no mark.
- As bob (following her): the run's feed card and its page carry "Weekly distance goal met". Her profile and All goals list only "Run 20 mi a week" at 8 of 20 mi (her Only me run and the Only me goal left out), with no "said so" line.
- Moving the mark: as alice, a 3.5 mi Only me run later on Friday, then deleting the 4 mi run. The AppView moved the mark to the Only me run within seconds; This week still says "Friday's run said so" and opens it. As bob, the feed then shows no mark anywhere: the run carrying it is Only me.
- Found on the way: the local PDS's published `space.athlete` declaration (lexicons.test) had been republished from a checkout without add-goals, so a session's space grant lacked `goal.goal` and the switch's write was refused (`Missing required scope … collection=app.activitytracker.goal.goal&action=update`). Republished with `docker/scripts/publish-lexicons.sh`; the app's account page named the gap ("Sign in again to use: Goals that aren't public"), and after signing in again the refused write went out from the upload queue's Send again. Not checked here: whether a title typed into the web manual form's Title field saves (the walk's 4 mi run saved untitled, so This week's line read "shows on it").

Mark goals walk (goal-marks 9.2, 2026-12-11, local stack, web app):
- As alice: set FTP 200 W in Training zones with zones shown to Followers (the AppView kept one FTP entry, from her Followers space). From the Porter Rockwell (southbound) segment page, "Set a time goal" opened New goal preset to Mark, Segment time and that segment; saved "under 4:00" (Followers, Say when it's met on), and the segment page then said "Your goal: under 4:00". Added "FTP 220 W" (Followers). A Public ride over the segment in 3:30 met the goal: its logbook says "Segment time goal met" and the AppView derived the mark; an Only me ride in 4:40 and a Followers run (best efforts 400 m to 5 km) followed. Her feed tiles, Goals Marks list and profile card read "FTP 220 W · 200 of 220 W" and "Segment time under 4:00 · Best 3:30 ✓"; the goal's page charts both attempts ("2 attempts · best 3:30") with the met one filled.
- As bob (following her): her Goals list shows both mark goals (her Only me distance goal left out), and the Public ride carries "Segment time goal met". Opening the segment goal crashed the web app ("a line needs two points"): bob is served one attempt, since the Only me ride is withheld, and the mark chart drew a line of it. A mark's chart now needs two attempts and is left out under that, the "Best 3:30" card saying what one would (`MarkTextsTest.oneAttemptDrawsNoLine`); his page shows Best 3:30 and no chart. Her Followers run opens with its segments.
- As carol (not following): her Goals page lists neither mark goal, and the Public ride still says "Segment time goal met", as a Public activity's mark is public. Found on the way, from add-goals: a viewer who is served no goals gets the athlete's own empty state ("Set your first goal" with the four kinds, inert since `offersNew` is false) on both platforms instead of saying there is nothing to show.
- Nit: the mark's period label reads "Dec 11–11" for a goal set today.
