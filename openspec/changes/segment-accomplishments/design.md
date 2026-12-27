# Design

## Context

See proposal.md for why, and `specs/segments/personal-marks` for the rules. What this builds on:

- `SegmentViews.effortViews` serves `effortView.best`: whether an effort is its athlete's fastest on the segment among those the viewer may see, now. The activity page, Tracks card and segment page all read "PR" from it through `EffortTexts.pr`.
- `segment_efforts` holds each pass with its segment, athlete, activity, `e_bike`, `elapsed_s` and `best_lap_ms`, indexed on `(segment_uri, author_did, elapsed_s)`. `Activities` holds the start.
- `SegmentPlace.usesVisibleTo(viewer)` is the one rule for which efforts a viewer may see, and `plausibleEffort()` the speed cap.
- The design rules disagree: the Amber Is Kudos Rule says a personal record is never amber, while the Logbook panel's story draws its trophy in the like colour.

## Goals / Non-Goals

**Goals:**
- One pure function decides every mark, tested without a database.
- Marks need no upkeep: a changed, imported or deleted activity is right on the next read.

**Non-Goals:**
- Marks on boards, Mayors, lifts, snowmobile rides or unranked tracks.
- Notifying anyone of a PR.
- Changing how leaderboard places are counted or who sees them.

## Decisions

### 1. Two new fields, and `best` stays

`effortView` gains `personalMark`, an open string with known values `pr`, `firstTime`, `secondBest` and `thirdBest`, and `gainMs`, an integer, the time a PR took off the previous best. `getActivitySegments` and `getSegmentEfforts` set them. `best` keeps its meaning, because the segment page's "Best" and Record's live comparison need it, and older clients read it.

A new client talking to an older AppView gets no marks and shows none. It doesn't fall back to `best`, which would bring back the inflated PRs.

*Alternative:* redefine `best`. Rejected: it would silently change Record's comparison and what older clients show.

### 2. Marks are derived on read, by one pure function

For the segments on the page, `SegmentViews` reads the athlete's efforts (segment, activity, start, e-bike, time) and hands them to a pure `PersonalMarks` function. It groups them by segment and e-bike, takes each activity's fastest pass, walks the activities in start order (then by URI, for equal starts), and returns the mark, the gain and which effort was beaten.

This is one more indexed read per request. The existing `(segment_uri, author_did, …)` index covers it, so there's no migration.

*Alternative:* a derived table kept by triggers, as `goal_met_marks` is. Rejected for now: this page shows one activity, so the cost is bounded, while a table needs rederiving on every effort, trim, combination and delete. `activity-highlights` reads whole feed pages and may need one; it can then store this function's output.

### 3. The athlete is the viewer when marks are judged

The read in decision 2 uses `usesVisibleTo(author)`, not the requesting viewer, so Only me efforts count and everyone gets the same mark. Which efforts are served is unchanged: a mark travels only on an effort the viewer is already given.

`gainMs` is different. Subtracting it from the effort's time gives the earlier time exactly. It's served only when an effort holding the beaten time passes `usesVisibleTo(viewer)`.

*Alternative:* judge marks per viewer, as `best` is. Rejected by the product decision: a follower would read "First time" on what is the athlete's PR.

### 4. Times compare as boards compare them

Segments compare in whole seconds. Ranked tracks compare best laps to the tenth, as `rankMsOf` does. A tie is not a PR.

### 5. Words and order in shared code

`EffortTexts` returns the row's marks in order as `AppText`s with a kind: the personal mark, its gain, then the leaderboard place. The Segments heading's summary is an `ActivityPageTexts` function and the story stays in `ActivityLogbook`. Each UI only draws them. `EffortTexts.best` serves the segment page.

### 6. Colour and shape

- **PR on an activity's rows and the Tracks card:** the `MarkBadge` shape inverted, a filled trophy and "PR" in the card's colour on ink, so it is dark on a light card and light on a dark one. The fill carries it, not a colour.
- **On a segment's or ranked track's own page the two swap:** "Best" takes the solid badge with the trophy, since it is the time that stands, and a past PR takes the quiet neutral `MarkBadge` with the trophy. Only one kind of mark is solid in any list.
- **2nd and 3rd best, First time, and the gain:** muted text with no fill.
- **Leaderboard place:** text. A top 3 place has a medal icon in the podium amber, which the Amber Is Kudos Rule already allows.
- **The story's trophy** turns to ink, which ends the disagreement. `DESIGN.md`'s Logbook panel and Small badges entries are updated to match.

The Impeccable round (`.impeccable/mocks/decision/accomplishments-options.html` and `accomplishments-surfaces.html`, uncommitted working material) compared this with a neutral badge and an amber one. The user chose the solid badge and the swap on 2026-12-26.

*Alternatives:* the neutral badge, which nearly disappears on a dark card; an amber badge, which is weaker than ink in the dark, competes with the podium medal beside it and would change the Amber Is Kudos Rule. The solid badge is the one exception to small badges being quiet, and `DESIGN.md` says so.

The sketches draw the Compose look only. iOS uses the same marks in its own list style, and its snapshots are reviewed in tasks group 6.

## Risks / Trade-offs

- [A mark hints at efforts the viewer can't see. A PR withheld from a visible effort shows that a hidden one was at least as fast, and "2nd best" shows there were others.] → Accepted by the product decision. The hidden effort, its date, activity and exact time are never served. `privacy-model.md` records the exception and its limit.
- [The gain leaks a hidden time] → Decision 3, with an AppView test for a follower and an Only me previous best.
- [An athlete with hundreds of rides on many segments makes the page slow] → A test bounds an activity with 30 segments and 500 earlier efforts on each. If it fails, move the walk into SQL aggregates behind the same function's tests.
- [Counts drop when this ships, as first attempts stop being PRs] → Intended. "First time" shows where they went.
- [A mark changes when an older activity is imported] → Intended, and specified.

## Migration Plan

1. Deploy the AppView first. Older clients ignore the new fields.
2. Ship the clients. Rolling a client back restores today's PR from `best`.
