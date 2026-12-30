# feed/detail-visibility Specification

## Purpose

Lets an athlete choose, for each category of an activity's data (start time, heart rate, power, pace/speed, calories, map, physiology, cadence and running form, and dive), who may see it. Each category's choice holds everywhere that data appears: summary stats, charts, laps and legs.

## Requirements

### Requirement: Every piece of activity data has one category
Every summary field, stream channel, and lap or leg field of an activity SHALL belong to exactly one detail category (Start time, Heart rate, Power, Pace/Speed, Calories, Map, Physiology, Cadence & running form, Dive, Gear, Ticks or Sets) or be core. Core data SHALL always be at the activity's visibility. Data in no category SHALL be core.

#### Scenario: Heart rate everywhere it appears
- **WHEN** an activity has average and max heart rate, a heart rate channel, and laps with heart rate
- **THEN** all of them are in the Heart rate category

#### Scenario: Power family
- **WHEN** an activity has average, max and normalized power, work, and power, left/right balance, torque effectiveness, pedal smoothness, platform center offset and form power channels
- **THEN** all of them are in the Power category

#### Scenario: Physiology
- **WHEN** an activity has respiration rate, core temperature, SmO2 or total hemoglobin channels
- **THEN** they are in the Physiology category

#### Scenario: Cadence and running form
- **WHEN** an activity has average and max cadence, a cadence channel, laps with cadence, and vertical oscillation, stance time, step length, vertical ratio, stance time balance or leg spring stiffness channels
- **THEN** all of them are in the Cadence & running form category

#### Scenario: Dive
- **WHEN** a dive has depth, ppO2, CNS, N2 load, NDL, deco stop depth and time, TTS, gas switch, dive alert or tank pressure data
- **THEN** all of them are in the Dive category, and the dive summary (such as max depth and bottom time) is core

#### Scenario: Gear
- **WHEN** an activity lists the gear it used
- **THEN** that list is in the Gear category

#### Scenario: Core fields aren't hidden
- **WHEN** an athlete sets every category of a Public activity to Only me
- **THEN** any viewer still sees its sport, title, date, distance, elapsed and moving time, elevation gain, and its distance, altitude and temperature charts

#### Scenario: Uncategorized data is core
- **WHEN** an activity has gears, e-bike, jumps, grit or flow data
- **THEN** it is stored and served at the activity's visibility

#### Scenario: Ticks
- **WHEN** a climb lists the routes the athlete ticked (`climbing/route-ticks`)
- **THEN** those ticks are in the Ticks category

#### Scenario: Sets
- **WHEN** a workout has sets and the summary its picture is drawn from (`feed/effort-pictures`)
- **THEN** its sets, their rests, the summary, the set count and the total weight are all in the Sets category

### Requirement: Each category has its own visibility
Each detail category of an activity SHALL have one visibility: Public, Followers, Mutuals or Only me. It SHALL be the activity's visibility or narrower, in the order Public, Followers, Mutuals, Only me. Narrowing the activity SHALL narrow every wider category to match. Widening the activity SHALL leave the categories as they are.

#### Scenario: Public run, private heart rate
- **WHEN** an athlete publishes a Public run with Heart rate set to Only me
- **THEN** any viewer sees the run and its pace, and only the athlete sees its average heart rate, max heart rate, heart rate chart and lap heart rates

#### Scenario: Wider not offered
- **WHEN** an athlete picks the Power visibility for a Mutuals activity
- **THEN** only Mutuals and Only me are offered

#### Scenario: Narrowing the activity drags categories
- **WHEN** a Public activity with Public Calories and Followers Power is changed to Mutuals
- **THEN** Calories and Power both become Mutuals

#### Scenario: Widening leaves categories
- **WHEN** a Followers activity with Followers Heart rate is changed to Public
- **THEN** Heart rate stays Followers

### Requirement: Summary fields stored at their category's tier
A summary field whose category is at the activity's visibility SHALL be on the `feed.activity` record. A field whose category is narrower SHALL NOT be on the `feed.activity` record. Instead it SHALL be on a `feed.activityDetails` record, with the activity's rkey, in the athlete's tier space for that category's visibility. There SHALL be at most one details record per tier, and none in the repo.

#### Scenario: Public activity, Followers power
- **WHEN** an athlete publishes a Public ride with Power set to Followers
- **THEN** the repo's `feed.activity` record has no power fields, and their `followers` space has a `feed.activityDetails` record with the ride's rkey holding average, max and normalized power and work

#### Scenario: Two hidden tiers
- **WHEN** a Public ride has Calories at Mutuals and Heart rate at Only me
- **THEN** the calories are on a details record in the `mutuals` space, the heart rate fields are on one in the `self` space, and the repo's record has neither

#### Scenario: Nothing hidden
- **WHEN** every category of an activity is at the activity's visibility
- **THEN** the activity has no details record anywhere

### Requirement: Hidden start time keeps only the date
When an activity's Start time category is narrower than the activity, the `feed.activity` record's `startedAt` SHALL be the start of the activity's local day (by its `utcOffset`). The exact start SHALL be on the details record for the Start time tier. A viewer admitted to that tier SHALL be shown the exact start, and every other viewer SHALL be shown only the date.

#### Scenario: Morning run with hidden start
- **WHEN** an athlete publishes a Public run that started at 06:12 local time with Start time set to Only me
- **THEN** the repo record's `startedAt` is that day's local midnight, and other viewers see the date with no time of day

#### Scenario: Owner sees the time
- **WHEN** the athlete opens that run
- **THEN** it shows the 06:12 start

#### Scenario: Date filters
- **WHEN** a viewer filters an athlete's activities by a start date range
- **THEN** an activity with a hidden start time matches by its date, and the filter reveals nothing finer

### Requirement: Hidden map leaves no polyline
When an activity's Map category is narrower than the activity, the `feed.activity` record SHALL carry no `polyline`. The trimmed polyline SHALL be on the details record for the Map tier. Privacy-zone trimming SHALL apply to it as it does to every polyline.

#### Scenario: Public run with map Only me
- **WHEN** an athlete publishes a Public run with Map set to Only me
- **THEN** other viewers see the run without a map, and the athlete sees the trimmed map on their own feed card

#### Scenario: Elevation chart is core
- **WHEN** a Public run has Map set to Only me
- **THEN** any viewer sees its elevation chart

### Requirement: Streams split by tier
An activity's channels SHALL be stored in one `feed.activityStreams` record per tier that holds any of them. Each record, with the activity's rkey, SHALL be in the repo for Public or in the athlete's tier space otherwise, and SHALL hold only the channels whose category is at that tier, plus the time array. Core channels SHALL be in the activity's tier record. Where a streams record is stored SHALL be its only visibility.

#### Scenario: Public speed, Only-me heart rate
- **WHEN** a Public run has Pace/Speed Public and Heart rate Only me
- **THEN** the repo's streams record holds speed and no heart rate, and the `self` space's streams record holds heart rate and no speed

#### Scenario: All channels at one tier
- **WHEN** every category with channels is at the same tier
- **THEN** the activity has a single streams record, at that tier's place

### Requirement: Laps and legs split by tier
Each lap and leg field SHALL be stored in the streams record for its category's tier. Each streams record that holds any field of a lap or leg SHALL also hold that lap's or leg's start and elapsed time, so viewers can line them up. The lap and leg structure (start, elapsed and moving time, distance, ascent and descent, intensity, trigger, sport), lengths and sets are core, and SHALL be in the activity's tier record.

#### Scenario: Lap heart rate hidden
- **WHEN** a Public run with laps has Heart rate Only me
- **THEN** the laps in the repo's streams record have no heart rate fields, and the `self` record's laps hold each lap's start, elapsed time, and average and max heart rate

### Requirement: Viewers get the tiers they're admitted to
For each activity a viewer may see, the AppView SHALL serve the union of its data from every tier the viewer is admitted to: the activity record, details records and streams records. It SHALL serve nothing from a tier the viewer isn't admitted to, and each field, channel and lap SHALL be served at most once. When the same field is in two tiers the viewer is admitted to, the narrower tier's value SHALL win.

#### Scenario: Follower sees Followers power
- **WHEN** an effective follower opens a Public ride whose Power is Followers and Heart rate Only me
- **THEN** they get the ride's power summary and power chart, and no heart rate

#### Scenario: Stranger
- **WHEN** a signed-out viewer opens that ride
- **THEN** they get neither power nor heart rate

#### Scenario: Details in the repo ignored
- **WHEN** an athlete's repo holds a `feed.activityDetails` record
- **THEN** no viewer is served anything from it

#### Scenario: Details for an activity the viewer can't see
- **WHEN** a viewer may not see a Followers activity but is admitted to the `followers` tier of another of the athlete's activities
- **THEN** they get nothing of the hidden activity's details

### Requirement: Streams data that can't be fetched isn't fetched on every view
When the AppView can't get a streams record's data, it SHALL serve the viewer the other parts as it does now, and remember the failure. Data that isn't valid streams data, or is too large, SHALL never be fetched again under the same content id. Data that was missing, or whose host couldn't be reached, SHALL be fetched again only after a pause that grows with each failure, up to one hour. A later successful fetch SHALL be served and SHALL clear the failure.

#### Scenario: PDS down
- **WHEN** the PDS holding a Public ride's streams data is unreachable and ten viewers open the ride within a minute
- **THEN** the AppView tries the PDS once, each viewer gets the ride without that part, and the AppView tries again only after the pause

#### Scenario: PDS back
- **WHEN** the PDS is reachable again and a viewer opens the ride after the pause
- **THEN** the AppView fetches the data and serves the ride's streams, and later views use the held data

#### Scenario: Undecodable data
- **WHEN** a streams record names data that isn't valid streams data
- **THEN** the AppView fetches it once, and every later view leaves that part out without fetching it

### Requirement: Streams data is fetched once, and parts together
The AppView SHALL fetch the streams data of an activity's parts at the same time, not one after another. Several views asking at once for the same data the AppView doesn't hold SHALL cause one fetch. Sharing a fetch SHALL NOT serve a part to a viewer its tier doesn't admit.

#### Scenario: Two tiers fetched together
- **WHEN** a follower opens a ride with Public and Followers streams records, neither held yet
- **THEN** the AppView fetches both at the same time

#### Scenario: Two viewers at once
- **WHEN** two viewers open the same newly published ride at the same moment
- **THEN** the AppView fetches its streams data once, and both get it

#### Scenario: Shared fetch and a stranger
- **WHEN** a stranger opens a ride while its Followers data is being fetched for a follower
- **THEN** the stranger gets only the ride's Public streams

### Requirement: Clients show only what they're given
The feed card, activity page, charts and lap table SHALL show a hidden category's data only when the viewer was served it. They SHALL leave it out without a placeholder value. On their own activity, the athlete SHALL see every category, each marked with its visibility where narrower than the activity.

#### Scenario: Hidden heart rate on the feed card
- **WHEN** a viewer not admitted to a run's Heart rate tier sees it in their feed
- **THEN** the card shows no heart rate stat and no gap where one would be

#### Scenario: Athlete's own view
- **WHEN** the athlete opens their Public run with Heart rate Only me
- **THEN** they see the heart rate stats and chart, marked as Only me

### Requirement: Changing a category's visibility never loses data
When an activity's category visibilities change, the client SHALL write each place the data moves to before removing it from the place it leaves. If the change fails part way, every field and channel SHALL still be stored in at least one place, and the device that made the change SHALL finish it on a later run without the athlete saving again.

#### Scenario: Heart rate narrowed from Public to Only me
- **WHEN** an athlete narrows Heart rate on a Public run and the rewrite of the repo record fails after the `self` details and streams were written
- **THEN** the heart rate data is in the `self` space and still in the repo, and a later run removes it from the repo

#### Scenario: Category widened
- **WHEN** an athlete widens Calories on a Public run from Only me to Public
- **THEN** the calories end up on the repo's activity record, and the `self` details record no longer has them

#### Scenario: Narrowing queued offline
- **WHEN** an athlete narrows Map on a Public run to Followers while offline
- **THEN** the athlete's own views show Map as Followers at once, marked as waiting to upload, and the map leaves the repo once the device is back online

### Requirement: Default visibility per category
An athlete SHALL be able to set a default visibility for each category in Settings, stored on their `actor.activityDefaults` record in their `self` space. A category default wider than the default activity visibility SHALL be read as the activity default. A category never set SHALL start at the default activity visibility, except Gear, which SHALL start at Only me. There SHALL be no separate charts default.

#### Scenario: Never set
- **WHEN** an athlete who never set any defaults starts a new activity
- **THEN** the activity and every category except Gear start as Public, and Gear starts as Only me

#### Scenario: Only the activity default set
- **WHEN** an athlete whose defaults record sets only the activity visibility, Followers, starts a new activity
- **THEN** every category except Gear starts as Followers, and Gear starts as Only me

#### Scenario: Gear default set
- **WHEN** an athlete whose activity default is Public sets the Gear default to Public
- **THEN** the Gear category of a new activity starts as Public

#### Scenario: Old charts default ignored
- **WHEN** an athlete's defaults record still has a `chartsVisibility` of Only me and no category defaults, with activity Public
- **THEN** every category of a new activity except Gear starts as Public

#### Scenario: Category default capped
- **WHEN** an athlete sets the default activity visibility to Mutuals while the Calories default is Public
- **THEN** the Calories default becomes Mutuals

#### Scenario: Changing defaults leaves past activities
- **WHEN** an athlete changes the Heart rate default to Only me
- **THEN** their past activities keep their heart rate visibility

### Requirement: Categories chosen for each activity
Recording, manual entry, import and batch import SHALL each let the athlete set the visibility of each category the new activity has data in (for a batch, any selected activity; for a recording, Start time, Map, and Pace and speed), prefilled from the defaults, on every platform. Gear SHALL count as data whenever the activity lists gear. Changing them SHALL affect only that activity or batch. Editing SHALL let the athlete change them, within the cap. A category with no data SHALL NOT be offered.

#### Scenario: Override for one activity
- **WHEN** an athlete whose Power default is Only me sets one import's Power to Public
- **THEN** that activity's power is Public, and the default stays Only me

#### Scenario: Batch import
- **WHEN** an athlete imports several dives at once with Heart rate Followers
- **THEN** every activity in the batch has Heart rate Followers

#### Scenario: Edit after publishing
- **WHEN** an athlete opens edit for a Public ride and sets Power to Mutuals
- **THEN** after saving, only the athlete and their mutuals get its power data

#### Scenario: Importing a mountain bike ride
- **WHEN** an athlete imports a mountain bike ride file with a GPS track, heart rate, power, speed, cadence and calories, and no dive or physiology data, and picks no gear
- **THEN** the form offers Start time, Heart rate, Power, Pace and speed, Calories, Map and Cadence, and doesn't offer Physiology, Dive data or Gear

#### Scenario: Dive without a GPS track
- **WHEN** an athlete imports a dive with depth and heart rate data and no GPS track
- **THEN** the form offers Dive data and Heart rate, and doesn't offer Map

#### Scenario: Batch offers the union
- **WHEN** an athlete selects two dives from a logbook, only one of which has tank pressures and only the other heart rate
- **THEN** the form offers both Dive data and Heart rate

#### Scenario: Manual entry
- **WHEN** an athlete fills in a manual entry with a duration and no distance
- **THEN** the form offers only Start time

#### Scenario: Manual entry with a distance
- **WHEN** the athlete then enters a distance
- **THEN** the form also offers Pace and speed

#### Scenario: Recording
- **WHEN** an athlete starts a recording
- **THEN** the form offers Start time, Map, and Pace and speed

#### Scenario: Gear picked
- **WHEN** an athlete picks a bike for a recording before saving it
- **THEN** the form also offers Gear

#### Scenario: Choice kept while the offer changes
- **WHEN** an athlete on a manual entry sets Pace and speed to Only me, clears the distance, then enters it again
- **THEN** Pace and speed is offered again at Only me

#### Scenario: Category not offered publishes nothing
- **WHEN** an athlete whose Dive data default is Only me saves a manual entry
- **THEN** the activity has no Only-me details or streams record for it

### Requirement: Cadence label follows the activity's data
On a form for one activity, the Cadence category SHALL be labelled "Cadence" unless the activity has running-form data (vertical oscillation, stance time, step length, vertical ratio, stance time balance or leg spring stiffness). Then it SHALL be labelled "Cadence and running form". Default visibility in Settings SHALL keep the label "Cadence and running form".

#### Scenario: Ride with pedalling cadence
- **WHEN** an athlete imports a ride with a cadence channel and no running-form channels
- **THEN** its Cadence picker is labelled "Cadence"

#### Scenario: Run with running dynamics
- **WHEN** an athlete edits a run with cadence and stance time channels
- **THEN** its picker is labelled "Cadence and running form"

#### Scenario: Defaults
- **WHEN** an athlete opens default visibility in Settings
- **THEN** the category is labelled "Cadence and running form"

### Requirement: Activities from before categories
An activity with no details records and a single streams record SHALL be served as before: its record's fields at the activity's visibility, and its channels at the streams record's tier. Editing one SHALL show each category at the visibility its data is served at now. Saving SHALL store it by category, after warning if core charts would become more visible.

#### Scenario: Old Public run with Only-me charts
- **WHEN** a viewer opens a Public run published before this change with Only-me charts
- **THEN** they see its summary stats and no charts, as before

#### Scenario: Editing an old run
- **WHEN** the athlete opens edit for that run
- **THEN** every category with channels shows Only me and the others Public

#### Scenario: Core charts widened by the first edit
- **WHEN** the athlete saves that run's edit
- **THEN** the client first says its elevation and distance charts will become Public, and saves only if they confirm

### Requirement: Own exports hold every category
Exporting their own activity SHALL give the athlete a file with every field and channel the activity has, whatever each category's visibility.

#### Scenario: Export with hidden heart rate
- **WHEN** an athlete exports a Public run whose Heart rate is Only me
- **THEN** the exported file holds its heart rate samples

### Requirement: Remembered streams fetch failures record why
A remembered failure to get a streams record's data SHALL record why and when it last failed: the fetch error, a content id mismatch, data too large, or data that isn't valid streams data. It SHALL NOT record any of the fetched bytes or a message quoting them.

#### Scenario: Unreachable host
- **WHEN** fetching a ride's streams data fails because its PDS can't be reached
- **THEN** the remembered failure records the connection error and its time

#### Scenario: Not streams data
- **WHEN** a streams record names data that isn't valid streams data
- **THEN** the remembered failure says it isn't streams data, and contains nothing of the data

### Requirement: Edit shows each detail's audience on its row
On Edit activity each detail category offered SHALL be a row of Who sees it showing the category's name and its audience mark, opening in place to its choices as the activity form lists them. A choice wider than the activity's SHALL be listed dimmed with why. Narrowing the activity SHALL update every row it narrows before saving.

#### Scenario: Narrowing drags a row
- **WHEN** alice sets her Public ride to Followers on Edit while its Power is Public
- **THEN** the Power row's mark reads "Followers" at once

#### Scenario: Wider choice dimmed
- **WHEN** alice opens Heart rate on her Followers ride
- **THEN** Public is listed dimmed, saying it's wider than who sees the activity

### Requirement: A venue pick is Map data
An activity's venue pick SHALL belong to the Map category. A pick naming a venue SHALL count as Map data, so an activity with no track is offered Map once it has one, prefilled from the athlete's Map default, and the pick follows Map's tier as the polyline does: on the `feed.activity` record only when Map is at the activity's visibility, otherwise only on the Map tier's details record.

#### Scenario: Pool swim with no GPS
- **WHEN** an athlete whose Map default is Followers picks a venue for a Public pool swim with no track
- **THEN** Edit offers Map at Followers, the public record carries no venue, and the Followers details record carries the pick

#### Scenario: No pick
- **WHEN** a pool swim has no track and no venue
- **THEN** the form doesn't offer Map

#### Scenario: Map at the activity's tier
- **WHEN** a Followers pool swim's Map is Followers and it names a venue
- **THEN** the activity record in the Followers space carries the pick and there is no details record for it

### Requirement: Sets follow the activity until chosen
An activity whose Sets visibility was never chosen SHALL keep its sets at the activity's own visibility, so workouts saved before the Sets detail existed SHALL be as visible as they were. Narrowing Sets SHALL take the sets and everything made from them away from viewers it no longer admits, on every page, card and picture.

#### Scenario: Workout from before
- **WHEN** a follower opens alice's Followers workout imported before the Sets detail existed
- **THEN** its sets table and sets picture show as before

#### Scenario: Weights kept to followers
- **WHEN** alice sets Sets to Followers on her Public "Leg day"
- **THEN** a viewer who doesn't follow her sees its title and time, and no exercise, set count, weight or sets picture

#### Scenario: Next picture
- **WHEN** that viewer sees its feed card and its heart rate is Public
- **THEN** the card opens with the heart rate picture

### Requirement: A typed figure's mark goes with it
The mark that a figure was typed SHALL be stored and served only where the figure is, and SHALL move with it when its category's visibility changes. A corrected distance's recorded value SHALL be core, as distance is.

#### Scenario: Private heart rate
- **WHEN** alice adds an average heart rate at Only me to a Public ride
- **THEN** the figure and its mark are both in her Only me space, and the ride's public record has neither

#### Scenario: Widened later
- **WHEN** she changes Heart rate to Public
- **THEN** other viewers see the figure, and that it was added by hand

### Requirement: The recorded start is Start time data
The recorded start and UTC offset of an activity whose time was corrected SHALL be in the Start time category. They SHALL be stored and served only at its tier, and SHALL move with it when its visibility changes. A wider record SHALL hold nothing that says the time was changed.

#### Scenario: Hidden start
- **WHEN** alice moves a Public ride whose Start time is Only me from December 25 to December 26
- **THEN** its public record says December 26 with no time, and only her Only me space says when it was recorded

#### Scenario: Hidden later
- **WHEN** alice changes Start time from Public to Only me on a ride she moved
- **THEN** its public record no longer holds the recorded start
