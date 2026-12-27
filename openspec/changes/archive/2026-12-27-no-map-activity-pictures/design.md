# Design

## Context

See proposal.md for why. What shapes the approach:

- `ActivityCardContent` (`:app-common-api`) chooses a card's head once for Compose and SwiftUI: the mosaic, a chart (splits or depth), or none. The page has only the mosaic.
- Timelines serve the activity record, not its streams. The card's charts come from small summaries the client writes at save (`CardPreviewData`: `lapSpeeds`, `depthProfile`, `skiRuns`, at most 60 values).
- `DetailCategory` splits summary fields by tier. Sets and lengths are core; heart rate and power are categories.
- Only the athlete's client can write their records. `RouteTrimmer.sweep` already rewrites all of an athlete's activities through the outbox.

The look was chosen on 2026-12-26 from four sketched directions (Decisions, One form per sport).

## Goals / Non-Goals

**Goals:**
- One choice of picture, made in Kotlin, for both surfaces and both UIs.
- A page that draws its picture at once, without waiting for streams.
- Every existing activity upgraded once, with throwaway code.

**Non-Goals:**
- Changing cards or pages of activities whose route the viewer sees.
- Serving streams in timelines.
- Supporting older app versions: the app isn't in production, and its only accounts move to the new build together.

## Decisions

### One form per sport
Chosen by the user from `.impeccable/mocks/decision/no-map-pictures.html` (direction D; `?v=compare`, `?v=cases`, `?v=more`, `?v=d`). Each sport gets the form that says most about it:

| Picture | Form | Why not the others |
|---|---|---|
| Sets | rows by exercise; bars in a photo's small tile | upright bars have no room for exercise names |
| Lengths, runs | bars | a pool seen from above turns solid at 100 lengths and never shows speed |
| Routes | lines rising to their grade | rows lose the order climbed |
| Heart rate, power, splits, depth | line | averages by quarter hide intervals |

Every picture shares one frame, so the feed still reads as one system: the tonal tile, the title leading, the caption trailing, 16dp inside. Charts are 120dp tall in a card's head as today, and 200dp from 480dp wide and on the page. Sets rows take the height they need.

Lengths and runs use the splits chart's look, a tinted fill under a 2dp violet edge, since solid bars at this size outweigh the maps around them. Set blocks (12dp tall, 3dp corners) and route lines are small enough to be solid. At large text sizes a row's blocks move under its name.

The sketches carry Android's styling. iOS draws the same forms from the same Kotlin models with its own type and corners.

### Summaries on the record, not derived by the AppView
New optional fields on `feed.activity`:

| Field | Holds | Category |
|---|---|---|
| `setPreview` | up to 60 active sets: exercise, category, reps, weight | core |
| `setCount`, `setVolume` | all active sets; grams lifted over sets with reps and weight | core |
| `lengthTimes` | up to 200 swum lengths, in seconds | core |
| `lengthRests` | indices of the lengths followed by a rest | core |
| `lengthCount` | all swum lengths, since a long swim's are averaged into 200 | core |
| `heartRateProfile` | 60 evenly spaced averages in bpm, 0 for no reading | Heart rate |
| `powerProfile` | 60 evenly spaced averages in watts | Power |

The last two are also on `feed.activityDetails`. *Alternative:* the AppView derives them from streams. That avoids rewriting records, but the server would fetch and parse every stream blob, other clients would get nothing, and it departs from how splits and depth work.

`setCount` and `setVolume` cover every set, so the caption stays right past 60. A swim of more than 200 lengths merges neighbours evenly, so its bars still span the swim, and `lengthCount` keeps the caption right.

A reading holds until the next sample, for at most 30 seconds, so a file that skips seconds has no false gaps. A part that was recorded is at least 1, so coasting at 0 W isn't drawn as a gap.

### One choice of picture
`CardPreviews` becomes the owner of the choice for card and page. Automatic order: sets, lengths, routes, runs, depth, splits, power, heart rate. The most specific to the sport comes first, and heart rate last because nearly everything has it. The choice runs over what the viewer was served, so a hidden kind falls through to the next.

With a visible route, automatic stays as today (runs, splits, depth under the figures). Power and heart rate show there only when the athlete picks them, or most outdoor cards would grow a chart.

"None" applies to the card alone: its purpose is a shorter card, and the page shows the same data anyway.

### Photos beside the picture
`MediaMosaic` gains an effort tile. Photos take the large tile, since a photo says more than a chart, and the picture takes the small one. With two or more photos the second stacks above the picture and carries the count. In the small tile the picture keeps its title and drops its caption.

### The page doesn't show one chart twice
The page draws its picture from the summary. The card for that data starts as a strip and the next chart card opens as the lead. Tapping the picture scrolls to the section and opens it, as the section bar does. Sets, lengths and routes keep their tables and cards, which add names and numbers the picture lacks.

### Climb grades in the tick summary
`tickSummary` gains `climbs`: grade, grade system and sent, in climbing order. No route names, so timelines stay small. It is built from the ticks already loaded for the summary, after the same tier check. Routes are placed by the sort index the hardest send uses; a tick on a route that isn't indexed is left out.

### The upgrade is a one-time job
A temporary step in `RepositorySessionSteps.runWork`:

1. List the account's activities, details and streams records in every place. The streams record's `channels` names what it holds, so an activity is a candidate only when a source exists and its summary is missing.
2. Newest first, build the summaries with the code a save uses, and queue one rewrite through the outbox as a bulk write. The outbox already waits out rate limits and applies a change to the record as it is when sent.

A record carrying the field is done, so an interrupted run picks up at the next sign-in. The upload row shows it as any bulk upload. Once every account is upgraded, the step is deleted. *Alternative:* a lasting feature with its own spec, stored progress and hidden uploads, which isn't worth it for a few accounts before release.

The same rewrite gives runs saved before best efforts (goals/goal-marks) theirs, for the planned `activity-highlights`: only runs with a distance stream and at least the shortest standard distance, at the Pace/Speed category's tier, and none when the distance is stored narrower than the activity. One side effect: a "distance time goal met" mark may move to an older run that met the goal first.

### Summaries never go wider than their source
The upgrade and every save write each summary at its source's place. A core source held narrower than its activity (records from before detail categories) gives no summary.

## Risks / Trade-offs

- [The upgrade writes a heart rate summary too widely, and repo records are public] → It uses the same tier split as a save, tested with Heart rate at Only me before it runs on real accounts.
- [A rewrite is taken for news] → Feed position doesn't change for an old activity. A test covers notifications, likes, comments, post time and segment matching.
- [Records grow] → About 1 KB at most for typical activities, bounded by the lexicon and again by the indexer.
- [The feed becomes a wall of violet] → One picture per card, unchanged colour rules, and a look at a mixed feed before release.
- [Strength cards read as a list among charts] → The shared frame, and a look at a mixed feed before release.
- [Bars and dots mean nothing to a screen reader] → Each picture is one image with a spoken summary.

## Migration Plan

1. Deploy the AppView, then build the clients with the pictures, the summaries and the upgrade step.
2. Run the upgrade on the local stack, then on the real accounts, and check their feeds.
3. Delete the upgrade step.

Rollback: remove the step. The new fields are optional and harmless.
