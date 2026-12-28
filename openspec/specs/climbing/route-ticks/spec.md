# climbing/route-ticks Specification

## Purpose

Ticks: the routes an athlete climbed on a climbing activity, each with a result, an optional felt grade and a note, stored as an activity detail at its own tier; and what is derived from them for viewers: a route's ascents and consensus grade, an activity's Routes card, and an athlete's pyramid of sends.

## Requirements

### Requirement: A tick records a route climbed on an activity
An activity SHALL hold its ticks as an ordered list of at most 100, in the order climbed. A tick SHALL name a route and hold a result: onsight, flash, redpoint, pinkpoint, repeat, attempt, top-rope or follow. It MAY hold the grade the route felt like, in the route's grade system, and a note of at most 280 graphemes.

#### Scenario: Three ticks
- **WHEN** alice ticks Bathtub Mary (onsight), Breakfast Burrito (flash) and Return of Chris Snyder (redpoint, felt 5.11b, "Clipped the chains at last") on her climb
- **THEN** the activity holds those three ticks in that order, and all three count as sends

### Requirement: Which results are sends
Onsight, flash, redpoint, pinkpoint and repeat SHALL count as sends; attempt, top-rope and follow SHALL NOT. Results are an open set: a result a client doesn't know SHALL show as written and count as no send.

#### Scenario: Attempt
- **WHEN** an athlete ticks Mercy the Huff as an attempt
- **THEN** the tick is kept but counts as no send

### Requirement: Ticks only on outdoor climbing
Ticks SHALL be offered and indexed only on activities of sport Climb whose sub-sport is not indoor (Climb and Bouldering). The AppView SHALL ignore ticks on any other activity. A tick naming a route that isn't indexed SHALL be kept on the activity and counted once the route is indexed.

#### Scenario: Indoor climb
- **WHEN** an activity of sub-sport indoor carries ticks
- **THEN** the AppView indexes none of them, and the editor offers no Routes strip

### Requirement: Ticks are their own detail category
Ticks SHALL be in the Ticks detail category (`feed/detail-visibility`), no wider than the activity and starting at the activity's visibility when unset. The ticks SHALL be on the `feed.activity` record when Ticks is at the activity's visibility, and otherwise only on the `feed.activityDetails` record in the athlete's tier space for Ticks' visibility. They SHALL never be on a route or any other record.

#### Scenario: Public climb, Followers ticks
- **WHEN** an athlete publishes a Public climb with Ticks set to Followers
- **THEN** the repo's `feed.activity` has no ticks, and the `followers` space's details record for the climb holds them

### Requirement: A tick is served only at its tier
The AppView SHALL index each tick with a tier: the narrowest of its activity's visibility and its Ticks category. It SHALL serve a tick, and anything that names or counts it individually, only to viewers that tier admits (`visibleTo`), never across a block, never from a taken-down activity, and never from a recording or a member of a combined activity.

#### Scenario: Stranger and Followers ticks
- **WHEN** a signed-out viewer opens a Public climb whose Ticks are Followers
- **THEN** they get no ticks, no Routes card and no ascents of that climb on any route page

#### Scenario: Blocked climber
- **WHEN** a viewer has blocked an athlete
- **THEN** that athlete's ticks are left out of every route's ascents, consensus and counts the viewer is served

### Requirement: The tick editor
Edit activity SHALL show a Routes strip in its About it card, under Crag, for outdoor Climb and Bouldering. Closed, it SHALL read the tick count and the hardest send ("3 routes · hardest 5.11c"), or "None". Open, it SHALL list the ticks (grade chip, name, result and felt grade) and Add route. The Save bar SHALL name the change "Routes".

#### Scenario: Strip closed
- **WHEN** alice opens Edit activity on her climb with three ticks
- **THEN** the Routes strip reads "3 routes · hardest 5.11c"

### Requirement: Add route lists the crag's routes and searches the rest
Add route SHALL list the activity's crag's routes by grade, with a search over every crag's routes (`feed.searchRoutes`) ending in Add a missing route (`climbing/route-records`).

#### Scenario: Picking from the crag
- **WHEN** alice taps Add route on her Left Flank climb
- **THEN** Left Flank's routes are listed easiest first, under the search field

#### Scenario: No crag
- **WHEN** a climb has no crag visit and no pick
- **THEN** Add route opens on the search alone

### Requirement: The tick sheet
Picking a route, or a tick in the open strip, SHALL open the tick sheet, committing from its header (Cancel, the route's name, Add for a new tick or Done for an existing one). Under the title it SHALL show the route's grade, style, length and crag, then Result, Felt like and a note. An existing tick's sheet SHALL offer Remove. On iOS it SHALL be a native sheet with the toolbar's cancellation and confirmation actions.

#### Scenario: Redpoint felt soft
- **WHEN** alice picks Return of Chris Snyder, chooses Redpoint, steps Felt like down once and taps Add
- **THEN** the strip lists it as "Redpoint · felt 5.11b", and Save counts the change

### Requirement: The tick sheet's result and felt grade
Result SHALL be a choice list: Onsight, Flash and Redpoint, then More… opening Pinkpoint, Repeat, Attempt, Top-rope and Follow; for a boulder problem Flash, Send (stored as redpoint), Repeat and Attempt. Felt like SHALL be a stepper starting at the route's grade and moving one grade of its system per step (on iOS a native stepper).

#### Scenario: Boulder problem
- **WHEN** an athlete ticks a V4 problem
- **THEN** the sheet offers Flash, Send, Repeat and Attempt, and Felt like steps V3, V4, V5

#### Scenario: Ungraded route
- **WHEN** a route has no grade in a known system
- **THEN** the sheet shows no Felt like stepper

### Requirement: Ticks are written with the activity
Ticks SHALL be saved with the activity's other edits through the outbox, laid out by tier as the Ticks category says, and moved between places when Ticks' visibility changes, as every category's data is (`feed/detail-visibility`). Until the AppView serves an edit, the athlete's own views SHALL show its ticks with each send's go and first-send mark worked out from the ticks the AppView last served for that activity: a route's first served send there gives the athlete's ticks of it in other activities since their last send, and whether they sent it before, and the count starts again after a send in the edit. A route with no served send in the activity SHALL show neither until the AppView answers, except for sends after one of its sends in the edit.

#### Scenario: Saved offline
- **WHEN** alice adds ticks and saves while offline
- **THEN** her own views show them at once, marked as waiting to upload, and they reach her PDS once she's back online

#### Scenario: Go and first send at once
- **WHEN** alice's redpoint of Return of Chris Snyder was served as her 2nd go and not her first send, and she adds an attempt before it in the same climb
- **THEN** her views show "3rd go" on the redpoint at once and no New, before the AppView serves the edit

#### Scenario: Too little known
- **WHEN** alice turns a served attempt of Breakfast Burrito into a flash
- **THEN** her views show no go and no New on the flash until the AppView serves it

### Requirement: An activity's ticks are served with it
`feed.getActivity` SHALL serve, to viewers the Ticks tier admits, each tick with its route's name, grade, grade system, style, crag and status, and whether it is the athlete's first send of that route among the ticks the viewer may see. Timelines SHALL serve for each such activity only the tick count, the hardest send's grade, and each indexed route's grade, grade system and whether it was sent, in the order climbed.

#### Scenario: New send
- **WHEN** a follower opens alice's climb, and her earlier ticks of Breakfast Burrito are all attempts
- **THEN** Breakfast Burrito's flash is marked as a first send

#### Scenario: Earlier send hidden
- **WHEN** an athlete's earlier send of a route is Only me and a follower opens a later climb with a repeat of it
- **THEN** the follower sees the repeat, and whether it is a first send is judged only from ticks they may see

#### Scenario: Climb in a timeline
- **WHEN** a follower's timeline serves alice's climb of three routes
- **THEN** it carries three grades with their results, and no route's name, crag or note

#### Scenario: Ticks hidden in a timeline
- **WHEN** the timeline is served to a viewer her Ticks tier doesn't admit
- **THEN** it carries no count, grade or result for that climb

### Requirement: The activity page's Routes card
A climbing activity whose ticks the viewer may see SHALL show a Routes card under the Crag card: Stat Blocks Routes (the tick count), Hardest send (the hardest send's grade, left out with no send) and New (first sends, left out at zero), then one row per tick, hardest first, each the grade chip, the name, the felt grade and note as the row's line, and the result chip trailing, opening the route. The owner SHALL see the Ticks audience mark on the card when Ticks is narrower than the activity.

#### Scenario: Alice's climb
- **WHEN** a follower opens alice's climb
- **THEN** its Routes card shows 3 Routes, Hardest send 5.11c and 2 New, then Return of Chris Snyder, Breakfast Burrito and Bathtub Mary

#### Scenario: Ticks hidden
- **WHEN** a viewer may see the climb but not its Ticks tier
- **THEN** the page shows no Routes card

### Requirement: Results read as ink chips
A result SHALL show as an outlined chip in ink: dark outline for a send, light outline for anything else. No result SHALL be coloured.

#### Scenario: Attempt
- **WHEN** a Routes card lists an attempt
- **THEN** its chip reads Attempt with the light outline

### Requirement: A route's ascents
`feed.getRouteAscents` SHALL list a route's ticks that the viewer may see, newest first with sends before other results on the same day, each with its athlete, its activity's date, its result and its note, a send with which go it took (1 plus the athlete's ticks of the route, or a route duplicating it, since their previous send of it, among the ticks the viewer may see), and a cursor. An activity's ticks SHALL carry the same go. From a second go on, the ascent's line and the Routes card row SHALL name it ("2nd go"). It SHALL leave out athletes who hide from leaderboards, except the viewer's own ticks. The route page's Ascents card SHALL show them as rank rows without ranks, the viewer's own pinned first in the "you" tint, each opening its activity.

#### Scenario: Own ascent pinned
- **WHEN** alice opens Return of Chris Snyder
- **THEN** her redpoint is first, tinted, and the follows' ascents she may see follow it, newest first

#### Scenario: Which go a send took
- **WHEN** alice redpoints Return of Chris Snyder after two attempts, one of them Followers
- **THEN** bob, who follows her, sees "3rd go" on her ascent, and carol sees "2nd go"

#### Scenario: Hidden from leaderboards
- **WHEN** an athlete has chosen to hide from leaderboards
- **THEN** their ticks are left out of every other viewer's ascents and counts

### Requirement: A route's figures count only what the viewer may see
A route's Ascents figure SHALL count the sends the viewer may see under the ascents rules, and its Climbers figure the distinct athletes among them. A route's ascent count in lists SHALL be the same count, written with its word ("22 ascents").

#### Scenario: Private ticks not counted
- **WHEN** a route has 38 sends a viewer may see and 5 Only me sends
- **THEN** that viewer is shown 38 ascents

### Requirement: A route's consensus grade
A route's view SHALL carry its consensus: for each grade climbers said it felt like (a tick's felt grade, else the route's given grade), how many distinct climbers said it, counting each climber's latest tick the viewer may see under the ascents rules. The consensus SHALL be served only when at least 3 climbers count.

#### Scenario: Latest tick counts
- **WHEN** a climber ticked a route twice, felt 5.11d then 5.11c
- **THEN** the consensus counts them once, at 5.11c

#### Scenario: Too few climbers
- **WHEN** a viewer may see ticks of a route from only 2 climbers
- **THEN** the route's view carries no consensus

### Requirement: The Grade card
The route page's Grade card SHALL draw a bar per grade of the consensus in the system's order, the given grade bold, the most-said grade in the chart violet and the rest grey, with a line naming it ("Most say 5.11c, as given"; "Most say 5.11b, given 5.11c"). Without a consensus it SHALL show only the given grade ("Given 5.11c").

#### Scenario: Twelve climbers
- **WHEN** 12 climbers a viewer may see said 5.11b (3), 5.11c (7) and 5.11d (2)
- **THEN** the Grade card shows those three bars, 5.11c violet, and "Most say 5.11c, as given"

#### Scenario: Two climbers
- **WHEN** only 2 climbers' ticks are visible to a viewer
- **THEN** the Grade card shows "Given 5.11c" and no bars

### Requirement: An athlete's pyramid
`feed.getPyramid` SHALL take an athlete and a period (the last 12 months, or all time) and return, from that athlete's sends the viewer may see, the distinct routes first sent in the period, grouped by grade system and grade, each grade with its routes (name, crag, result, date), plus the hardest grade per system. Routes without a sort index SHALL be left out. Route systems and boulder systems (V-scale, Font) SHALL be kept apart.

#### Scenario: Follower's view
- **WHEN** a follower asks for alice's pyramid, and one of her 5.12a sends is Only me
- **THEN** that send isn't counted, and her hardest is the next grade the follower may see

### Requirement: The pyramid page
The pyramid page SHALL show chips for Routes and Boulders (each only when it has sends) and the period, then the figures Hardest, Sends and Most at, then the pyramid. Tapping a grade SHALL list its routes under the chart. When a chip holds sends in more than one system, it SHALL show the system with the most sends and offer the others by name.

#### Scenario: Alice's routes
- **WHEN** alice opens her pyramid
- **THEN** it shows 5.12a (1) at the top down to 5.10c (11), and tapping 5.11c lists its five routes

### Requirement: The pyramid chart
The pyramid SHALL be centred bars, one per grade, hardest on top, in the chart violet alone, each sized by its count with the grade before it and the count after it; at most 8 grades, the easier rest folded into one "Easier" bar.

#### Scenario: Many grades
- **WHEN** an athlete has sends at 11 YDS grades
- **THEN** the 7 hardest have bars and the 4 easiest are one "Easier" bar

### Requirement: The pyramid is native on iOS
The pyramid page SHALL be SwiftUI on iOS from the same presenter, with the chips as a native picker and the bars drawn natively.

#### Scenario: iOS pyramid
- **WHEN** a viewer opens a pyramid on iOS
- **THEN** it shows the same figures and bars as the shared page

### Requirement: Ticks end with their activity
Deleting an activity, or removing a tick, SHALL remove the tick from every derived view: ascents, counts, consensus, pyramids, and route statuses' counts on the next status pass.

#### Scenario: Activity deleted
- **WHEN** alice deletes her climb
- **THEN** its ticks no longer appear in any route's ascents or her pyramid

### Requirement: The Routes card marks a new hardest send
On the activity page's Routes card, the send that is the athlete's new hardest (`feed/activity-highlights`) SHALL carry the solid ink badge "New hardest send" under its row's line.

#### Scenario: New hardest send
- **GIVEN** alice's hardest earlier send is 5.11a
- **WHEN** a follower opens her climb with a redpoint of Return of Chris Snyder, 5.11c
- **THEN** that row carries "New hardest send", and no other row does

#### Scenario: Earlier harder send is hidden
- **GIVEN** alice sent a 5.12a on an earlier Only me climb
- **WHEN** a follower opens her climb with a 5.11c send
- **THEN** no row is marked, and nothing says that a harder send exists

### Requirement: Add activity offers the Routes strip
Add activity SHALL show the Routes strip and tick sheet Edit activity has, under Crag, for a climb that isn't indoors. Add route SHALL list the routes of the crag picked in the form, or open on the search alone with none picked. The ticks SHALL be saved with the activity.

#### Scenario: Logged in one go
- **WHEN** alice adds a climb at Left Flank, ticks Breakfast Burrito as a redpoint and saves
- **THEN** the climb's page shows the redpoint without her opening Edit

#### Scenario: Crag changed after ticking
- **WHEN** alice ticks a route at Left Flank, then picks Drive-By Crag
- **THEN** the tick stays, and Add route lists Drive-By Crag's routes

### Requirement: A tick waits for a route not sent yet
A tick of a route the athlete has just added SHALL be written only once the route has been, and SHALL always name the route as written. Until then the activity SHALL be saved without holding back, and its ticks SHALL follow with nothing more for the athlete to do. A route the athlete discards SHALL take its tick with it.

#### Scenario: Route added online
- **WHEN** alice adds a missing route from Add activity, ticks it and saves with a connection
- **THEN** the saved climb lists the tick

#### Scenario: Route added offline
- **WHEN** alice loses her connection before the new route is sent, and saves the climb
- **THEN** once she is back online the route, the climb and its ticks are all in her PDS

#### Scenario: Route refused
- **WHEN** her PDS refuses the new route and alice discards it
- **THEN** the climb keeps its other ticks, and that one is gone
