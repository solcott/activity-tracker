# record/manual-entry Specification

## Purpose

Lets an athlete log an activity nobody recorded, with the date, time and figures they know, and correct any of them later without losing the activity or what others wrote on it.

## Requirements

### Requirement: What a manual entry is
A manual entry SHALL be an activity that isn't combined and has no samples, no track and no source file. Sets typed by hand SHALL NOT count as samples. A copy accepted from an invite SHALL be a manual entry when it meets the same rule.

#### Scenario: Typed run
- **WHEN** alice saves a 52-minute run from Add activity
- **THEN** it is a manual entry

#### Scenario: Typed workout with sets
- **WHEN** alice's workout from Add activity has 8 typed sets
- **THEN** it is a manual entry

#### Scenario: Treadmill run from a watch
- **WHEN** alice opens Edit on a treadmill run imported from her watch's file
- **THEN** it isn't a manual entry, and Edit offers no When or Figures

#### Scenario: Copy without a recording
- **WHEN** bob accepts an invite to alice's typed swim, and opens Edit on his copy
- **THEN** Edit offers When and Figures

### Requirement: Add activity asks when it happened
Add activity SHALL offer the date and the start time, shown without opening anything. Until the athlete picks either, the activity SHALL end when it is saved, and the start shown SHALL move back as a duration is entered. Once either is picked, the start SHALL stay as picked.

#### Scenario: Just finished
- **WHEN** alice enters a 45-minute duration at 6:30 PM and saves without touching the date or start
- **THEN** the activity started at 5:45 PM today

#### Scenario: Yesterday's run
- **WHEN** alice picks yesterday and 7:10 AM, then enters 52 minutes and 30 seconds
- **THEN** the start stays 7:10 AM, and the saved run is dated yesterday at 7:10 AM

#### Scenario: Picked before the duration
- **WHEN** alice picks only yesterday's date and then changes the duration
- **THEN** the start shown doesn't move

### Requirement: The start can't be in the future
The date picker SHALL NOT offer a day after today, nor one before January 1, 1970. A start later than now SHALL be said under the field, and Save SHALL wait.

#### Scenario: Later today
- **WHEN** at 9:30 PM alice picks today at 9:50 PM
- **THEN** the form says that hasn't happened yet, and Save is unavailable

### Requirement: A new entry's time zone
A new entry's date and start SHALL be read in the device's time zone by the rules in force on that date, and that UTC offset SHALL be stored with it.

#### Scenario: Summer run logged in winter
- **WHEN** in December alice, in Denver, logs a run on July 4 at 7:00 AM
- **THEN** the run's UTC offset is −6:00, and it reads "July 4 … at 7:00 AM"

### Requirement: Duration in hours, minutes and seconds
The duration SHALL be entered as hours, minutes and seconds, from 1 second to 720 hours, and SHALL be required. Minutes or seconds over 59 SHALL carry over.

#### Scenario: Minutes alone
- **WHEN** alice leaves hours empty and enters 75 minutes
- **THEN** the activity's duration is 1:15:00

#### Scenario: No duration
- **WHEN** alice has entered a distance and no duration
- **THEN** Save is unavailable, and the save bar asks for a duration

### Requirement: Optional figures
Add activity SHALL offer distance, elevation gain and temperature, and, under More figures, average and max heart rate, average power and calories. All SHALL be optional, and an empty one SHALL store nothing. A distance or elevation gain of 0 SHALL store nothing. For a dive, the temperature SHALL be the Dive strip's water temperature instead, and distance and elevation gain SHALL be left out while empty (`feed/dive-editor`).

#### Scenario: Gym bike
- **WHEN** alice opens More figures on a 40-minute indoor ride and enters 142 average heart rate and 380 calories
- **THEN** the saved ride shows both, and no distance, elevation or power

#### Scenario: Left closed
- **WHEN** alice saves without opening More figures
- **THEN** the activity has no heart rate, power or calories

#### Scenario: Temperature typed before the sport
- **WHEN** alice enters a temperature of 26 °C and then picks a dive as the sport
- **THEN** the Dive strip's water temperature reads 26, and the figures no longer show a temperature

#### Scenario: Distance on a dive
- **WHEN** alice enters a distance of 0.4 km and then picks a dive
- **THEN** the distance stays in the figures, and elevation gain is left out

### Requirement: Figures have limits
A figure SHALL be refused outside these limits: distance 10,000 km, elevation gain 100,000 m, temperature −100 to 100 °C, heart rate 20 to 300 bpm, average power 1 to 5,000 W, calories 1 to 50,000. Max heart rate SHALL NOT be below the average. A refused figure SHALL say why under its field, and Save SHALL wait.

#### Scenario: Max below average
- **WHEN** alice enters an average heart rate of 172 and a max of 165
- **THEN** the max field says it can't be below the average, and Save is unavailable

#### Scenario: Stored value outside the limits
- **WHEN** alice opens an entry whose stored figure is outside a limit and changes only its title
- **THEN** she can save, and the figure stays as it was

### Requirement: Pace is worked out
Pace and speed SHALL come from distance and duration and SHALL NOT be typed. The form SHALL show when the activity ends and, once there is a distance and the sport has a pace or speed, that figure as the fields change.

#### Scenario: Distance entered
- **WHEN** alice has 52:30 from 7:10 AM and enters 10.2 km for a run
- **THEN** the form shows that it ends at 8:02 AM and a pace of 5:09 /km

#### Scenario: Distance removed
- **WHEN** alice clears the distance of a saved run and saves
- **THEN** the run has no distance, pace or speed

### Requirement: Edit activity changes when a manual entry happened
On a manual entry, Edit activity SHALL offer a When strip in About it, with the date and start time under the rules Add activity follows. Closed, it SHALL read the day and the start and end times. The entry's own UTC offset SHALL be kept, and the times SHALL read on it. A start the athlete didn't change SHALL be kept to the second.

#### Scenario: Moved to the right day
- **WHEN** alice moves a run saved as today at 5:41 PM to yesterday at 7:10 AM
- **THEN** its page, card and profile place show yesterday at 7:10 AM

#### Scenario: Edited from another time zone
- **WHEN** alice, home from Tokyo, opens a run she logged there at 6:00 AM
- **THEN** the start reads 6:00 AM, and saving a new date keeps Tokyo's offset

### Requirement: Edit activity changes a manual entry's figures
On a manual entry, Edit activity SHALL offer a Figures strip in About it with every figure Add activity offers, under the same limits. Closed, it SHALL read the distance, duration and pace or speed that it has. Clearing an optional figure SHALL remove it. Changing the duration SHALL move the end, not the start.

#### Scenario: Mistyped distance
- **WHEN** alice corrects a run's distance from 102 to 10.2 km and saves
- **THEN** the run shows 10.2 km with a pace to match, and keeps its likes, comments and link

#### Scenario: Longer than typed
- **WHEN** alice changes a duration from 50 to 55 minutes
- **THEN** the activity starts when it did and ends 5 minutes later

#### Scenario: Named in the save bar
- **WHEN** alice changes the date and the distance
- **THEN** the save bar reads "2 changes" over "When, Figures", and putting the distance back leaves "1 change" over "When"

### Requirement: Unchanged figures keep their stored value
A figure the athlete didn't change SHALL keep its exact stored value, whatever units the form shows. Switching units SHALL show unchanged figures in the new unit and SHALL leave typed digits as they are.

#### Scenario: Opened in miles
- **WHEN** alice opens a 10,000 m run in miles, changes only the temperature and saves
- **THEN** its distance is still exactly 10,000 m

### Requirement: Figures that can't be read aren't edited
When the app can't tell whether an activity is a manual entry, or can't read its figures, When and Figures SHALL say so and SHALL NOT open. The rest of the form SHALL still save and SHALL leave the figures as they are.

#### Scenario: No connection
- **WHEN** alice opens Edit offline on an old entry whose stored data isn't on the device
- **THEN** When and Figures say they couldn't be loaded, and she can still change who sees it

### Requirement: Each figure keeps to its detail
A typed or changed figure SHALL be stored and served at its detail category's visibility. The first figure in a category SHALL offer that category under who sees the activity, starting from the athlete's default and never wider than the activity.

#### Scenario: Private heart rate
- **WHEN** alice, whose Heart rate default is Only me, adds an average heart rate to a Public entry and saves
- **THEN** Who sees it offers Heart rate at Only me, and no other viewer is served the figure

#### Scenario: Hidden start
- **WHEN** alice changes the start of a Public entry whose Start time is Only me
- **THEN** other viewers are served only its new day

### Requirement: What follows an edited entry
Once saved, a changed date, duration or distance SHALL count wherever the activity does: the athlete's profile order, week, goals and gear use, and club stats. The entry SHALL keep its address, likes and comments, and SHALL take its place in feeds by the usual rule (`feed/timeline-order`), never above when it was posted.

#### Scenario: Into last week
- **WHEN** on Monday alice moves an entry saved that morning to Sunday
- **THEN** this week loses its time and distance, last week gains them, and her weekly goals follow

#### Scenario: Old entry corrected
- **WHEN** alice corrects the distance of an entry from two months ago
- **THEN** it doesn't move up in anyone's feed

### Requirement: Edits work offline
Changing an entry's date or figures SHALL work offline once they are on the device. The athlete's own views and week SHALL show the change at once, and the form SHALL open from it if it is opened again before it is sent. A title changed afterwards SHALL NOT bring old figures back.

#### Scenario: Two offline edits
- **WHEN** alice corrects an entry's distance offline, then opens Edit again and changes its title
- **THEN** the form shows the corrected distance, and once both are sent the entry has the new distance and the new title

### Requirement: Manual entry is native on iOS
On iOS the date and start SHALL use the system's date and time pickers, and the duration a picker of hours, minutes and seconds. Each figure SHALL be a row with its value trailing. When and Figures SHALL fold as Edit activity's other rows do. A screen reader SHALL read each figure with its unit.

#### Scenario: Accessibility text size
- **WHEN** alice opens Add activity on iPhone at an accessibility text size
- **THEN** every label and value is readable in full, and nothing overlaps

### Requirement: Add activity offers what the sport brings
Add activity SHALL offer, in one card with Sport and under the rules Edit activity follows: Crag for a climb, Routes for a climb that isn't indoors, Venue for a sport some venue facility admits, Pool for a Swim or Pool Swim, Dive site and Dive for a dive, and Sets for a workout. All SHALL be optional. A sport that brings none SHALL show Sport alone.

#### Scenario: A climb
- **WHEN** alice picks Climb in Add activity
- **THEN** Crag, Routes and Venue appear under Sport, each reading "None"

#### Scenario: An indoor climb
- **WHEN** alice picks Indoor Climb
- **THEN** the card offers Crag and Venue, and no Routes

#### Scenario: A pool swim
- **WHEN** alice picks a pool swim
- **THEN** the card offers Venue, then Pool

#### Scenario: A dive
- **WHEN** alice picks a dive and enters "Ginnie Springs" as its site
- **THEN** the saved dive's page names Ginnie Springs

#### Scenario: A run
- **WHEN** alice picks Trail Run
- **THEN** the card holds Sport alone

### Requirement: Changing the sport keeps what was picked
Changing the sport SHALL hide the strips the new one doesn't bring and SHALL NOT save what they held. Changing back before saving SHALL show them as they were.

#### Scenario: Changed and changed back
- **WHEN** alice picks Left Flank on a climb, changes the sport to Hike, then back to Climb
- **THEN** Crag reads "Left Flank · your pick"

#### Scenario: Saved as another sport
- **WHEN** alice picks Left Flank, changes the sport to Hike and saves
- **THEN** the hike has no crag, and Who sees it had stopped offering Map

### Requirement: Places and routes are saved with the entry
Saving SHALL store the crag, venue, routes and dive site with the activity, the crag and venue at Map's visibility and the routes at Ticks'. Picking the first one in a category SHALL offer that category under Who sees it, starting from the athlete's default. None SHALL store no pick.

#### Scenario: Private map
- **WHEN** alice, whose Map default is Only me, adds a Public climb at Left Flank with no routes
- **THEN** Who sees it offers Map at Only me, and no other viewer is served the crag

#### Scenario: Saved offline
- **WHEN** alice saves a climb with a crag and two routes while offline
- **THEN** the activity, crag and routes reach her PDS once she is back online, with nothing more for her to do

### Requirement: A private map hides the crag pick, not a ticked route's crag
Map's visibility SHALL cover the crag pick and the visit it makes, not the crag a ticked route names: a route is a public record under its crag, so a tick is served with its route's crag to whoever Ticks admits (`climbing/route-ticks`).

#### Scenario: Private map with public ticks
- **WHEN** alice adds a Public climb at Left Flank with Map at Only me, Ticks at Public and a tick of Bathtub Mary
- **THEN** no other viewer is served her crag pick or her visit, and the tick still names Bathtub Mary's crag

#### Scenario: Private map and private ticks
- **WHEN** alice sets both Map and Ticks to Only me on that climb
- **THEN** no other viewer is served the crag or the route

### Requirement: Nothing typed is lost to another page
Opening another page from Add or Edit activity and coming back SHALL keep everything entered in the form, saved or not: the figures, title, description, photos, sport, places, routes, sets, gear and who sees it.

#### Scenario: Adding a missing route
- **WHEN** alice has typed a description, added two photos and set the audience to Followers, then adds a missing route and returns
- **THEN** all three are as she left them, and the new route's tick sheet is open

#### Scenario: Backing out of the route
- **WHEN** alice opens Add a missing route from Edit activity with an unsaved description, and goes back without adding one
- **THEN** her description is still there, and the save bar still counts it

### Requirement: The Pool strip
Add activity on a Swim or Pool Swim, and Edit activity on a manual entry of either or one that holds a pool length or a number of lengths, SHALL offer a Pool strip after Venue: the pool (25 m, 50 m, 25 yd or another length in meters or yards) and the number of lengths. Both SHALL be optional, and a pool picked with no lengths SHALL offer Clear pool. Closed, it SHALL read the lengths and pool it has, or "None".

#### Scenario: A counted swim
- **WHEN** alice adds a pool swim, picks 25 yd and enters 64 lengths
- **THEN** the closed strip reads "64 × 25 yd"

#### Scenario: Pool alone
- **WHEN** alice picks 50 m and enters no lengths
- **THEN** the closed strip reads "50 m pool", and the saved swim's page shows a 50 m pool

#### Scenario: Open water
- **WHEN** alice picks Open Water Swim in Add activity
- **THEN** no Pool strip is offered

#### Scenario: Sport changed later
- **WHEN** alice changes a saved swim with 64 lengths to Water Fitness, then opens Edit again
- **THEN** the Pool strip is still offered, and she can clear the lengths

#### Scenario: Recorded swim
- **WHEN** alice opens Edit on a pool swim imported from her watch
- **THEN** no Pool strip is offered

### Requirement: Lengths give the distance
While a swim has a number of lengths, its distance SHALL be that number times the pool's length, to the nearest meter. The form SHALL show the sum and SHALL NOT let the distance be typed, saying it comes from the lengths. Clearing the lengths SHALL bring back the distance the form had before them. Pace SHALL follow.

#### Scenario: Yards
- **WHEN** alice enters 64 lengths of a 25 yd pool in 32:30, in metric
- **THEN** the strip reads "64 × 25 yd = 1,600 yd (1.46 km)", the distance shows 1.46 km and the pace 2:13 /100 m

#### Scenario: Lengths cleared
- **WHEN** alice typed a distance of 1.5 km, entered 40 lengths of 25 m, then clears the lengths
- **THEN** the distance reads 1.5 km again and can be typed

#### Scenario: Distance alone
- **WHEN** alice types a distance of 1.5 km and leaves the strip closed
- **THEN** the swim is saved with that distance, no pool length and no number of lengths

### Requirement: Typed lengths read back exactly
The number of lengths SHALL be stored as typed. Opening the swim again, in any units, and changing its title, venue, sport or who sees it SHALL leave the number, the pool length and the distance exactly as stored.

#### Scenario: Made private
- **WHEN** alice changes a swim typed as 64 × 25 yd from Public to Only me and opens Edit again
- **THEN** the strip still reads "64 × 25 yd"

#### Scenario: Pool corrected
- **WHEN** alice changes that swim's pool from 25 yd to 25 m and saves
- **THEN** it still has 64 lengths, and its distance is 1,600 m

### Requirement: Pool and lengths have limits
A pool SHALL be 5 to 100 meters long, or as much in yards, with up to two decimals. Lengths SHALL be a whole number from 1 to 10,000. Lengths with no pool chosen SHALL ask for one. A refused field SHALL say why under it, and Save SHALL wait.

#### Scenario: No pool chosen
- **WHEN** alice enters 40 lengths with no pool chosen
- **THEN** the strip asks her to choose a pool, and Save is unavailable

#### Scenario: Hotel pool
- **WHEN** alice picks Other and enters 12.5 m, then 30 lengths
- **THEN** the distance is 375 m

### Requirement: The pool starts from where the athlete swims
With no pool stored or picked, the strip SHALL start on the pool of the athlete's latest swim at the entry's venue, else the venue's pool length, else the pool of their latest pool swim, from the swims the device holds, and SHALL say which. It SHALL store it only once lengths are entered, or a pool is picked.

#### Scenario: Two pools at one center
- **WHEN** alice picks a venue whose pool length is 50 m, where she last swam in the 25 yd pool
- **THEN** the strip starts on 25 yd and says it is from her last swim there

#### Scenario: New venue
- **WHEN** alice picks a venue with a 25 m pool where she has never swum
- **THEN** the strip starts on 25 m and says it is the venue's

#### Scenario: Not used
- **WHEN** alice leaves the strip closed with a pool suggested
- **THEN** it reads "None", and the swim is saved with no pool length

### Requirement: A suggested pool doesn't change a distance
Once lengths are entered or a pool is picked, picking another venue SHALL NOT change the pool.

#### Scenario: Venue picked last
- **WHEN** alice enters 40 lengths on a suggested 25 m pool, then picks a venue with a 50 m pool
- **THEN** the pool stays 25 m and the distance 1,000 m

### Requirement: Pool changes are named and work offline
The save bar SHALL name a changed Pool strip as "Pool", and SHALL NOT also name Figures for the distance that followed. Changing the pool or lengths SHALL work offline once they are on the device.

#### Scenario: Lengths corrected
- **WHEN** alice changes a saved swim's lengths from 64 to 66
- **THEN** the save bar reads "1 change" over "Pool"

#### Scenario: Offline
- **WHEN** alice corrects the lengths offline, then changes the title, and comes back online
- **THEN** the swim has the new lengths, their distance and the new title

### Requirement: The Pool strip is native on iOS
On iOS the pool SHALL be the system's inline picker and the lengths a row with its value trailing. A screen reader SHALL read the pool's unit in full and the distance as coming from the lengths.

#### Scenario: Accessibility text size
- **WHEN** alice opens the strip on iPhone at an accessibility text size
- **THEN** every choice, label and value is readable in full, and nothing overlaps
