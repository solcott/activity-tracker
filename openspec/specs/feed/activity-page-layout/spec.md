# feed/activity-page-layout Specification

## Purpose

How an activity's page and its import preview present the activity's data: the headline figures, one card per metric, the training-load card, the full stats list and the layout for each window width, so every figure is readable on Android, iOS, desktop and web.

## Requirements

### Requirement: Hero figures by sport
The activity page SHALL open with a hero row of at most six figures, chosen and ordered by the activity's sport family. A figure the viewer was not served, or that `feed/activity-stats` leaves out, SHALL be skipped without a gap. Ride: distance, moving time, elevation gain, avg speed, avg power, calories. Run, walk, hike: distance, moving time, avg pace, elevation gain, avg heart rate, calories.

#### Scenario: Mountain bike ride with power
- **WHEN** a viewer admitted to every category opens a mountain bike ride with distance, moving time, elevation gain, speed, power and calories
- **THEN** the hero shows, in order, distance, moving time, elevation gain, avg speed, avg power and calories

#### Scenario: Hidden power
- **WHEN** a viewer not admitted to a ride's Power tier opens it
- **THEN** the hero shows its other figures with no avg power and no empty slot

#### Scenario: Run
- **WHEN** a run with distance, moving time, pace, elevation gain, heart rate and calories is opened
- **THEN** the hero shows distance, moving time, avg pace, elevation gain, avg heart rate and calories

### Requirement: Hero figures for other sports
The hero SHALL use these orders for the other sport families. Swim: distance, moving time, avg pace per 100, avg heart rate, calories. Dive: max depth, dive time, minimum water temperature, avg depth. Ski and snowboard: runs, descent, moving time, max speed. Sports without a pace or speed: time, avg heart rate, calories, then sets or reps when recorded. Any other sport SHALL use the ride order without avg power.

#### Scenario: Dive
- **WHEN** a dive with depths, a dive time and water temperatures is opened
- **THEN** the hero shows max depth, dive time, minimum water temperature and avg depth

#### Scenario: Strength workout
- **WHEN** a strength workout with no distance, a heart rate and recorded sets is opened
- **THEN** the hero shows time, avg heart rate, calories and its sets, and no distance

### Requirement: Readable figures
Every figure on the page and the import preview SHALL show its full label, wrapping to more lines rather than being cut off or ellipsized. Its value SHALL be shown in full, with its unit smaller than its number. Labels SHALL name the figure in full, such as "Normalized power" and "Avg speed", not a shortened form.

#### Scenario: Narrow window
- **WHEN** the page is shown in a 360dp-wide window
- **THEN** every hero and card label is shown in full, wrapping where it doesn't fit on one line

#### Scenario: Value with unit
- **WHEN** the hero shows a distance of 7.83 mi
- **THEN** "7.83" is drawn larger than "mi"

### Requirement: A card for each metric
The page SHALL show one card for each metric the activity has data for and the viewer was served: heart rate, power, cycling dynamics, speed, cadence, elevation, temperature, physiology, depth, oxygen, tank pressure, respiration, running dynamics, e-bike, gears, legs, lengths, sets and laps. The cards SHALL follow the sport's order (Lead card by sport). A strength workout SHALL show no speed, on a card, in its laps or in the average and maximum table, even when its file recorded one.

#### Scenario: Strength workout with recorded speed
- **WHEN** a strength workout whose file holds heart rate and speed streams is opened
- **THEN** the page shows a heart rate card and no speed card

#### Scenario: No streams
- **WHEN** a manually entered run with no streams is opened
- **THEN** the page shows the hero and no metric cards or strips

### Requirement: Chart cards open from strips
The first chart card SHALL open at full size, leaving out the one whose data the page's effort picture shows, which SHALL start as a strip; every other chart card SHALL show as a strip that opens in place, and an open card SHALL close back to its strip. Laps, legs, lengths and sets SHALL always show as tables.

#### Scenario: Ride with heart rate and power
- **WHEN** a ride with heart rate, power, speed, cadence and elevation streams is opened
- **THEN** the power card is open, and heart rate, speed, cadence and elevation show as strips in that order

#### Scenario: Opening a strip
- **WHEN** the viewer taps the heart rate strip
- **THEN** the heart rate card opens in its place with its chart and zones, and tapping its title closes it to a strip again

#### Scenario: Indoor ride pictured by its power
- **WHEN** an indoor ride whose effort picture is its power, with heart rate and cadence, is opened
- **THEN** the power card is a strip and the heart rate card is open

### Requirement: Metric card contents
A chart card SHALL show, in order: the metric's title; its headline figures (average and maximum, or what replaces them for the metric, such as normalized power beside power); its chart with the average marked; the metric's other figures as label and value rows; then the zones, power curve or gears the metric has.

#### Scenario: Power card
- **WHEN** a viewer admitted to Power opens a ride with power and power zones
- **THEN** the power card shows avg, max and normalized power, the power chart with its average line over the ride's elevation, work and the other power figures as rows, then time in power zones and the power curve

#### Scenario: Chart average matches the headline
- **WHEN** a pool swim whose stored average pace is 1:59 /100 yd, and whose speed samples average 2:00 /100 yd, is opened
- **THEN** the Pace card's headline, its chart's average line and the chart's description all give 1:59 /100 yd

#### Scenario: No stored average
- **WHEN** an activity with a heart rate stream but no stored average heart rate is opened
- **THEN** the heart rate card's headline and chart both give the stream's average

#### Scenario: Phone
- **WHEN** a ride with an elevation series is shown 390dp wide
- **THEN** its charts show the ride's elevation faintly behind them

#### Scenario: No elevation
- **WHEN** an indoor ride with no elevation series is opened
- **THEN** its charts show no elevation behind them

### Requirement: Training load card
When the viewer was served the activity's training load, the page SHALL show it in its own card above the metric cards: FTP, intensity factor, training stress score, aerobic and anaerobic training effect, exercise load, stamina, sweat loss and RMSSD, each where recorded. Stamina SHALL read as its starting and ending potential with its minimum. Sweat loss SHALL be in ml, or in fl oz for imperial units. Viewers not served it SHALL see no such card.

#### Scenario: Owner with training load
- **WHEN** an athlete opens their own ride with a training stress score and training effects
- **THEN** a training load card above the metric cards shows them

#### Scenario: Garmin physiology
- **WHEN** an athlete using metric units opens their own ride with exercise load 187, stamina from 100% to 70% with a minimum of 48%, and sweat loss of 764 ml
- **THEN** the training load card shows exercise load 187, stamina "100% → 70%" with minimum 48%, and sweat loss 764 ml

#### Scenario: Imperial sweat loss
- **WHEN** an athlete using imperial units opens the same ride
- **THEN** its sweat loss reads 25.8 fl oz

#### Scenario: Viewer without zones
- **WHEN** a viewer not admitted to the activity's zones opens it
- **THEN** there is no training load card

### Requirement: Pace card
For a sport timed by pace (runs, walks, hikes and swims), the speed card SHALL be a Pace card. Its headline SHALL give the average and best pace, per kilometer or mile, or per 100 m or yd swimming, and its chart SHALL plot pace with the faster pace at the top. Where the page draws elevation behind charts, the Pace card's chart SHALL draw it as every other card does, higher ground at the top, and SHALL NOT flip it with the pace line.

#### Scenario: Pace card
- **WHEN** a pool swim with a speed stream is opened
- **THEN** it shows a Pace card with the average and best pace per 100 and a pace chart, and no speed card

#### Scenario: Hilly run
- **WHEN** a run with pace and elevation streams is shown 900dp wide
- **THEN** its pace chart shows the run's elevation faintly behind the pace line, with each climb drawn rising, and the line and its fill stay readable over it

#### Scenario: Hilly run on a phone
- **WHEN** the same run is shown 390dp wide
- **THEN** its pace chart shows the run's elevation faintly behind the pace line, with each climb drawn rising, as on a wide window

### Requirement: All stats list
The All data page SHALL list every summary figure the viewer was served, including the hero's, as label and value rows in named groups: Timing, Distance & speed, Heart rate, Power, Cadence, Elevation, Work & energy, Temperature, Counts, Dive and Device. The start is the exception: it shows in the activity page's header instead (feed/activity-start-time). A group with no figures SHALL be left out. The activity page SHALL end with a row naming how many figures All data holds, which opens it.

#### Scenario: Dive computer summary
- **WHEN** a dive with a bottom time, a gas, a surface interval and end CNS is opened and the viewer opens All data
- **THEN** its Dive group shows each of them

#### Scenario: Figure not in the hero
- **WHEN** a ride with a descent and front and rear shift counts is opened and the viewer opens All data
- **THEN** it shows the descent under Elevation and the shifts under Counts

#### Scenario: Device
- **WHEN** an activity recorded on a Garmin Edge with a heart rate strap is opened and the viewer opens All data
- **THEN** its Device group names the Edge and the heart rate sensor

#### Scenario: Timing without the start
- **WHEN** a ride with moving and elapsed times is opened and the viewer opens All data
- **THEN** the Timing group shows moving time and elapsed time, and no start time

### Requirement: Elevation gain only when it says something
The hero and the stats list SHALL show elevation gain only when it is recorded, and for a swim only when it is above zero. Unlike distance, a missing elevation gain SHALL NOT be shown as a dash.

#### Scenario: Pool swim
- **WHEN** a pool swim with no elevation gain is opened
- **THEN** the stats list has no Elevation group

### Requirement: Layout by window width
The page SHALL arrange the same content by its window's width, on every platform alike. Below 600dp: one column of the header, the likes and comments block, the training load card, the lead card, the strips, the tables, segment efforts, lifts and the All data row.

#### Scenario: Phone
- **WHEN** the page is shown on a 390dp-wide iPhone or a 412dp-wide Android phone
- **THEN** it is one column, opening with the header

#### Scenario: Narrow desktop window
- **WHEN** a desktop or web window is resized to 500dp wide
- **THEN** the page shows the same one-column layout as a phone

#### Scenario: Comments before the cards
- **WHEN** a ride with eight metric cards and 14 comments is shown on a phone
- **THEN** the comments block shows right after the header and the likes, before the training load card and the cards

### Requirement: Layout from 600dp
From 600dp to under 840dp, the header SHALL show its words and figures beside its picture, then the rest as below 600dp with the strips two to a row.

#### Scenario: Medium window
- **WHEN** the page is shown in a 700dp-wide window
- **THEN** the header's figures and its mosaic sit side by side, and the strips below show two to a row

### Requirement: Layout from 840dp
From 840dp, the header SHALL span the page's width, its words and figures beside its picture. Under it, the lead card, the strips (two to a row once their area is 640dp wide), tables, segment efforts and lifts SHALL stand beside a trailing column with likes, the comments block, Together with, training load and the All data row. The header SHALL scroll away with the page, and the column SHALL then stay in view while the cards scroll.

#### Scenario: Wide desktop window
- **WHEN** the page is shown in a 1280dp-wide desktop or web window
- **THEN** the header spans both columns, the charts sit under it on the leading side, and likes, comments and training load beside them on the trailing side

#### Scenario: Scrolling the charts
- **WHEN** the viewer scrolls past the header in that window
- **THEN** the header leaves with the page and the trailing column stays in view

### Requirement: Avg and max table
The All data page SHALL show a table with one row per metric that has an average or maximum the viewer was served (heart rate, power, speed or pace, cadence, temperature), and columns Avg and Max. When the viewer was served a temperature stream, the table SHALL also have a Min column between Avg and Max, giving the lowest temperature, with an empty cell for every other metric. The activity page itself SHALL NOT show the table; each card's strip and headline give its average and maximum.

#### Scenario: All data
- **WHEN** a viewer opens All data for a ride with heart rate, power, speed and cadence
- **THEN** a table lists heart rate, power, speed and cadence, each with its average and maximum

#### Scenario: Wide window
- **WHEN** the same ride is shown 900dp wide
- **THEN** the activity page shows no avg/max table, and All data in the side pane has it

#### Scenario: Phone
- **WHEN** the same ride is shown 390dp wide
- **THEN** there is no avg/max table on the page, and each card's strip or headline shows its average and maximum

#### Scenario: Temperature range
- **WHEN** a ride whose temperature samples run from 16 to 27 °C and average 19.24 °C is opened in All data by a viewer using imperial units
- **THEN** the table has Avg, Min and Max columns, its temperature row reads 66.6 °F, 60.8 °F and 80.6 °F, and its other rows leave Min empty

#### Scenario: No temperature stream
- **WHEN** an indoor ride with no temperature stream is opened in All data
- **THEN** the table has only Avg and Max columns

### Requirement: Visibility shown where the data is
On their own activity, the athlete SHALL see each category narrower than the activity marked with its visibility on the card that shows it. Heart rate is marked on the heart rate card, power on the power card, and pace/speed on the speed card. The Start time category SHALL be marked by the start time, and Map by the map. Viewers SHALL see no such marks.

#### Scenario: Owner with private heart rate
- **WHEN** the athlete opens their Public ride with Heart rate Only me
- **THEN** the heart rate card's title is marked Only me, and no other card is marked

#### Scenario: Another viewer
- **WHEN** a follower opens the same ride
- **THEN** no card is marked with a visibility

### Requirement: Native card surfaces
Under the header, the page's cards SHALL sit on the page itself with no container, on every platform, as `ui/card-pages` says.

#### Scenario: iOS
- **WHEN** the page is shown on iOS
- **THEN** its cards sit on the page's own background with no raised section behind them

#### Scenario: Android
- **WHEN** the page is shown on Android
- **THEN** no card has an outline or a fill of its own

### Requirement: Import preview shows the page
Before saving a single activity, the import screen SHALL show what the activity's page will show its owner: the same hero, training load card, metric cards and stats list, built from the picked file. It SHALL show every category, whatever the visibility chosen, with each category marked as Requirement "Visibility shown where the data is" describes.

#### Scenario: FIT ride with power
- **WHEN** the athlete picks a FIT ride with heart rate, power and cadence
- **THEN** before saving they see its hero, its heart rate, power and cadence cards with charts and zones, and its stats list

#### Scenario: Narrowing a category
- **WHEN** the athlete sets the preview's Heart rate to Only me
- **THEN** the heart rate card stays shown and is marked Only me

### Requirement: Preview follows the chosen type
Changing the activity type on the import screen SHALL update the preview to that type's hero figures and stats, as Requirement "Hero figures by sport" describes, before the athlete saves.

#### Scenario: Ride to run
- **WHEN** the athlete changes a preview's type from Ride to Run
- **THEN** the hero shows avg pace in place of avg speed

### Requirement: Import save panel
The import screen SHALL keep its choices (type, title, description, photos, visibility, and the threshold changes saving makes) in a save panel apart from the preview. From 840dp wide the panel SHALL sit beside the preview. Below 840dp it SHALL follow the preview, with Save in the navigation bar on iOS and in a bottom action bar on Android, desktop and web.

#### Scenario: Wide window
- **WHEN** the athlete previews a ride in a 1200dp-wide window
- **THEN** the save panel is beside the preview

#### Scenario: iPhone
- **WHEN** the athlete previews a ride on an iPhone
- **THEN** the save panel follows the preview, and Save is in the navigation bar

#### Scenario: Android phone
- **WHEN** the athlete previews a ride on an Android phone
- **THEN** the save panel follows the preview, and Save is in a bottom action bar

### Requirement: Import notices above the preview
The import screen's duplicate notice and its time zone choice for a file without one SHALL show above the preview, since they change what it shows. An import of several activities, from a logbook or from several files or an archive, SHALL show its batch form in place of the preview.

#### Scenario: Zone-less dive log
- **WHEN** the athlete picks a dive log whose times have no zone
- **THEN** the time zone choice shows above the dive's hero

#### Scenario: Logbook
- **WHEN** the athlete picks a logbook of several dives
- **THEN** they see the batch form, not a single activity's preview

#### Scenario: Several files
- **WHEN** the athlete picks two FIT files at once
- **THEN** they see the batch form, not a single activity's preview

### Requirement: Charts break at gaps in their samples
A time-series chart on the activity page SHALL draw no line and no fill between two consecutive samples of a series that are further apart than that series' gap limit: 2 minutes, or four of its usual sample intervals when that is longer. This SHALL hold for every series drawn over time, including a second line, the elevation behind a chart and a dive's lines, on every activity, combined or not. A sample missing its value SHALL count as no sample. Gears and the power curve SHALL NOT break.

#### Scenario: Device change on a combined ride
- **WHEN** a combined ride whose bike computer stopped recording heart rate and power, and whose watch started recording 23 minutes later, is opened
- **THEN** its heart rate and power charts draw no line or fill across those 23 minutes, and the line resumes where the watch's samples begin

#### Scenario: Auto-pause on a single recording
- **WHEN** a ride recorded at one sample a second with a 10-minute auto-pause is opened
- **THEN** each of its charts breaks across the 10 minutes and draws unbroken on either side

#### Scenario: Short stops stay joined
- **WHEN** a ride recorded at one sample a second with a 90-second stop is opened
- **THEN** its charts draw unbroken lines across the stop

#### Scenario: Smart recording
- **WHEN** a ride with smart recording, samples 1 to 8 seconds apart and no longer gaps, is opened
- **THEN** its charts draw unbroken lines

#### Scenario: Sparse steady recording
- **WHEN** a run with heart rate logged every 60 seconds is opened
- **THEN** its heart rate chart draws one unbroken line

#### Scenario: Sensor dropout
- **WHEN** a ride whose heart rate strap stopped for 5 minutes while power kept recording is opened
- **THEN** the heart rate chart breaks across those 5 minutes and the power chart does not

#### Scenario: Gears
- **WHEN** a ride with a gear shift 10 minutes after the previous one is opened
- **THEN** the gears chart holds the earlier gear until the shift, unbroken

### Requirement: Thinned charts keep the recorded gaps
When a long series is thinned to fewer chart points, the chart SHALL break exactly where the recorded samples have a gap: no point SHALL be drawn inside a gap, and thinning SHALL neither hide a gap nor make one where the samples had none.

#### Scenario: Long ride with a short gap
- **WHEN** a 10-hour ride recorded at one sample a second, with a 3-minute gap in the middle, is opened
- **THEN** its charts break across those 3 minutes, with no point inside them, and draw unbroken elsewhere

### Requirement: A chart's average is its headline's
The average a chart card's chart marks, and the average and maximum it gives a screen reader, SHALL be the ones its headline shows.

#### Scenario: Screen reader
- **WHEN** a screen reader reads the heart rate chart of a ride whose heart rate headline gives an average of 143 bpm and a maximum of 175 bpm
- **THEN** it reads an average of 143 bpm and a maximum of 175 bpm

### Requirement: Elevation behind charts
At every window width, when the activity has an elevation series the viewer was served, each other chart SHALL show it faintly behind its own series. This applies on the activity page and in the import preview.

#### Scenario: Wide window
- **WHEN** a ride with an elevation series and a heart rate stream is shown 1200dp wide
- **THEN** its heart rate chart shows the ride's elevation faintly behind the heart rate

#### Scenario: Phone
- **WHEN** a ride with an elevation series and a heart rate stream is shown 412dp wide on an Android phone
- **THEN** its heart rate chart shows the ride's elevation faintly behind the heart rate, as it does on a wide window

#### Scenario: Import preview on a phone
- **WHEN** a FIT file of a ride with altitude and heart rate is previewed for import 390dp wide
- **THEN** the preview's heart rate chart shows the ride's elevation faintly behind the heart rate

### Requirement: What the Counts, Dive and Device groups hold
The stats list's Counts group SHALL hold steps, strokes, jumps, shifts, runs, and a mountain bike ride's grit and flow beside its jumps. Its Dive group SHALL hold the dive computer's summary: bottom time, gases, surface interval, CNS, nitrogen, ascent and descent, conditions and its settings. Its Device group SHALL hold the recording device and each sensor.

#### Scenario: Mountain bike ride
- **WHEN** a mountain bike ride with jumps, grit and flow is opened
- **THEN** the stats list's Counts group shows its jumps with its grit and flow beside them

### Requirement: Grade shows its maximum only
The Elevation card's Grade chart SHALL give its maximum grade and SHALL NOT give an average grade: no average figure in its header, no average line on its chart, and none in its screen-reader description.

#### Scenario: Loop ride
- **WHEN** a viewer opens a ride that ends where it started, with a maximum grade of 13.2%
- **THEN** its Grade chart is headed "Max 13.2%" and draws no average line

#### Scenario: Screen reader
- **WHEN** a screen reader reads that ride's Grade chart
- **THEN** it reads its maximum grade and no average

### Requirement: Minimums beside maximums
Where the activity has the stream, the Elevation card SHALL show the lowest point beside the highest. The Temperature card's headline SHALL give average, minimum and maximum. The Respiration card's headline SHALL give average, minimum and maximum. Each minimum SHALL be the lowest sample of its stream the viewer was served.

#### Scenario: Mountain bike ride
- **WHEN** a viewer opens a ride whose elevation runs from 4,557 to 5,841 ft, whose temperature samples run from 16 to 27 °C and whose respiration runs from 16.4 to 42.4 brpm
- **THEN** the Elevation card shows lowest point 4,557 ft beside highest point 5,841 ft, the Temperature card shows min 60.8 °F and max 80.6 °F with its average, and the Respiration card shows min 16.4 brpm

#### Scenario: No elevation stream
- **WHEN** a viewer opens an indoor ride with no elevation stream
- **THEN** there is no lowest point

### Requirement: Minimums in the stats list
The stats list's Elevation group SHALL show the lowest elevation after the highest where the viewer was served the elevation stream. Its Temperature group SHALL show the minimum and maximum temperature after the average where the viewer was served the temperature stream.

#### Scenario: Ride stats
- **WHEN** a viewer opens the ride from Requirement "Minimums beside maximums"
- **THEN** the stats list's Elevation group lists elevation gain, descent, highest and lowest point, and its Temperature group lists avg, min and max temperature

### Requirement: Temperatures to one decimal
Wherever the app shows an activity's temperature (the page, the import preview, feed cards and dive stats), it SHALL show it to one decimal place in the viewer's units, so a whole-degree Celsius sample reads exactly in Fahrenheit.

#### Scenario: Fahrenheit
- **WHEN** a viewer using imperial units opens a ride whose samples peak at 27 °C
- **THEN** its maximum temperature reads 80.6 °F

#### Scenario: Celsius
- **WHEN** a viewer using metric units opens the same ride
- **THEN** its maximum temperature reads 27.0 °C

### Requirement: Reading a chart's values
Hovering, tapping or dragging across a chart over time on the activity page or the import preview SHALL show a readout for the main line's point nearest the pointer: a guideline down the chart, a dot on the line, and the point's time and value. The readout SHALL stay after a tap or a drag ends. It SHALL hide when the mouse leaves the chart, or when a drag starts mostly vertically, which scrolls the page.

#### Scenario: Drag across heart rate
- **WHEN** a viewer drags a finger sideways across a ride's heart rate chart and stops 1:20:31 into the ride
- **THEN** the readout follows the finger and, once the finger stops, shows "1:20:31 · 114 bpm · 5,026 ft" (time, heart rate and the elevation there) beside a dot on the heart rate line at that time

#### Scenario: Readout stays after release
- **WHEN** the viewer lifts the finger after a tap or a sideways drag
- **THEN** the readout stays where it was until the next touch

#### Scenario: Vertical drag scrolls the page
- **WHEN** a viewer puts a finger on a chart and drags mostly upward
- **THEN** the page scrolls and no readout is shown

#### Scenario: Hover on desktop
- **WHEN** a mouse moves over a chart on desktop or the web and then leaves it
- **THEN** the readout follows the pointer while it is over the chart, and hides when it leaves

#### Scenario: More lines on one chart
- **WHEN** a viewer drags across a dive's tank pressure chart with two tanks
- **THEN** the readout gives the first tank's value, and each tank line with a sample at that time gets a dot

### Requirement: Scrubbing keeps up with the display
Moving a chart's readout SHALL redraw only the readout, not the chart beneath it, so that dragging across a chart keeps up with the display's refresh rate on current phones.

#### Scenario: Drag on a 120 Hz phone
- **WHEN** a viewer on a Pixel 9 Pro XL (release build, 120 Hz) drags across a ride's heart rate chart for 4 seconds
- **THEN** no more than 5% of the frames drawn during the drag are janky

#### Scenario: Chart unchanged while scrubbing
- **WHEN** a viewer drags the readout across a chart with the elevation behind it
- **THEN** the line, its fill, the elevation, the average line and the axes do not move or flicker

### Requirement: The activity page is native on iOS
On iOS an activity's page SHALL be drawn with the system's own list and bar, in the shared page's words, its loading and failures as `ui/content-loading` says, with the sections the shared page has: header, route and photos, hero, likes, comments block, Together with, training load, metric cards with their charts, zones and laps, segment efforts and lifts, and stats.

#### Scenario: A ride with charts
- **WHEN** an athlete on iOS opens a ride with a route, heart rate, power and elevation streams and a comment
- **THEN** the page shows the ride's map, its hero figures, the comment in the comments block, and a native chart in each of those cards, drawn natively

#### Scenario: Failed load
- **WHEN** the activity fails to load on iOS
- **THEN** the page says why with Retry, as other native pages do

### Requirement: The native activity page lays out by width
On iOS, in a regular-width window at least 840pt wide, the native page SHALL put the mosaic, the logbook panel, likes, comments block, Together with, training load and the All data row in a side pane beside the lead card, strips, tables, segment efforts and lifts, each scrolling on its own, and SHALL show All data in that pane; otherwise it SHALL show one list in the shared page's compact order, with the section bar, and push All data as a page.

#### Scenario: iPad
- **WHEN** an activity with cards is opened on an iPad at full screen and the viewer opens All data
- **THEN** All data replaces the side pane's summary, with a close button, beside the cards

#### Scenario: iPhone
- **WHEN** the same activity is opened on an iPhone
- **THEN** it shows as one list, the mosaic first, and All data opens as a page of its own

### Requirement: The native activity page offers what the shared page offers
On iOS the owner's page SHALL offer in its bar the shared owner's menu, asking before Split and Delete as the shared page does, and someone else's page SHALL offer Report through the native report sheet. Export SHALL hand the built file to the system's share sheet. Whatever the page opens SHALL be the same screen the shared page opens.

#### Scenario: Deleting a grouped activity
- **WHEN** the owner chooses Delete on an activity with one other recording
- **THEN** an alert asks whether to delete both or only this one, in the shared page's words

#### Scenario: Reporting
- **WHEN** a viewer chooses Report on someone else's activity on iOS
- **THEN** the native report sheet opens for that activity

### Requirement: The native activity page draws every chart the shared page draws
On iOS each metric card SHALL draw the charts the shared card draws: effort lines with the elevation faintly behind them, a left/right pair's two legs on one chart, every tank on one chart, a dive's depth with its gas switches, warnings and deco ceiling, an e-bike's assist mode in steps, the power curve, and the gears in steps.

#### Scenario: A power card
- **WHEN** a ride with power and a power curve is opened on iOS
- **THEN** its power card shows the power chart with the elevation behind it, then the power curve, then its zones

The label of a marked moment SHALL stand on a backing and clear of every other marked moment's line and label, one under another where they are close.

#### Scenario: A dive with a gas switch
- **WHEN** a dive that switched to EAN50 at 25:00 is opened on iOS
- **THEN** its depth chart marks 25:00 with "EAN50"

#### Scenario: Pedal smoothness
- **WHEN** a ride with left and right pedal smoothness is opened on iOS
- **THEN** one chart draws both legs and its header gives each leg's average

### Requirement: The native activity page draws the structure tables
On iOS the legs, lengths and sets cards SHALL show their tables as the shared page does: a header row, then a row per leg, length or set, a rest or transition with its time only, each row read by a screen reader as one sentence.

#### Scenario: A pool swim
- **WHEN** a pool swim with 20 lengths and two rests is opened on iOS
- **THEN** its lengths card lists 22 rows, each length with its stroke, time, strokes and SWOLF, each rest with its time

### Requirement: A combined activity's cards name their sources on iOS
On iOS each card of a combined activity SHALL be captioned with the devices its data came from, in time order, as the shared card is.

#### Scenario: Two devices
- **WHEN** a combined ride's heart rate came from a Forerunner and then a phone
- **THEN** its heart rate card on iOS reads "From Forerunner, then Phone"

### Requirement: The owner edits a combination on iOS
On iOS the owner's combined activity SHALL offer Edit beside its members, opening a sheet with the members, each removable after a confirmation in the shared words, and the data sources, each kind switched on or off and, when more than one member recorded it, chosen from a menu; the sheet has only Done, since each change applies at once.

#### Scenario: Removing a member
- **WHEN** the owner chooses to remove a member in the sheet and confirms
- **THEN** that member is taken out of the combined activity

#### Scenario: Leaving a kind out
- **WHEN** the owner switches Heart rate off in the sheet
- **THEN** the combined activity is rebuilt without heart rate

### Requirement: Nested efforts show their guides and spans on iOS
On iOS each nested effort SHALL be joined to the effort it's nested under by guide lines in its indent, and each effort of a group with more than one SHALL have a bar under it marking its span within the group, as the shared card draws them.

#### Scenario: A segment within a climb
- **WHEN** an activity's efforts include a climb and a shorter segment within it
- **THEN** the shorter one is indented under the climb with a guide line to it, and each has a bar marking its share of the climb's span

### Requirement: Every UI draws a card's charts from the shared charts
The shared activity page and import preview SHALL draw each metric card's charts from the charts shared code builds for the card, the ones the native iOS page draws: each line with its title and header detail where the card's own don't say it, the power curve and the gears, each with its axis, labels, readouts, description, average, backdrop, other lines and marks.

#### Scenario: Several tanks
- **WHEN** a dive with two tanks is opened on Android
- **THEN** its tank pressure card draws both tanks on one chart headed by each tank's maximum, with no second "Tank pressure" title, as on iOS

#### Scenario: A dive's marks
- **WHEN** a dive that switched to EAN50 at 25:00 is opened on desktop
- **THEN** its depth chart marks 25:00 with "EAN50", as on iOS

### Requirement: A foot sport's cadence reads in steps per minute
On a run, walk or hike, everywhere the page shows cadence (the stats list, the cadence card and its chart, the average/max table and
the laps table) SHALL show it as steps per minute with the unit "spm": twice the cadence the activity stores, which files record per
foot. On a swim, it SHALL show the stored cadence as strokes per minute with the unit "strokes/min". Every other sport SHALL show the
stored cadence in rpm. What is stored SHALL NOT change.

#### Scenario: A run's cadence
- **WHEN** a viewer opens a run whose record stores an average cadence of 85 and a maximum of 92
- **THEN** its stats list shows average cadence 170 spm and maximum cadence 184 spm, and its cadence card charts the stream doubled, in spm

#### Scenario: A swim's stroke rate
- **WHEN** a viewer opens a swim whose record stores an average cadence of 30
- **THEN** its stats list shows average cadence 30 strokes/min, and its cadence card and laps table give strokes/min

#### Scenario: A ride's cadence
- **WHEN** a viewer opens a ride whose record stores an average cadence of 85
- **THEN** its stats list shows average cadence 85 rpm

#### Scenario: Exported as stored
- **WHEN** the owner exports that run as FIT
- **THEN** the file's cadence is 85, as stored

### Requirement: Media mosaic
The header SHALL hold a mosaic of the activity's route and photos the viewer may see. With a route, the map SHALL take the large tile and up to two photos SHALL stack beside it, the last saying how many more there are ("+2"). With no route, photos SHALL be laid out with the effort picture as `feed/feed-cards` says. With neither, the effort picture SHALL fill it; with nothing to picture, there SHALL be no mosaic.

#### Scenario: Ride with four photos
- **WHEN** a ride with a route and four photos is opened on a phone
- **THEN** the map fills the mosaic's large tile, two photos stack beside it, and the second says "+2"

#### Scenario: Dive with one photo
- **WHEN** a dive with no route, no depth profile and one photo is opened
- **THEN** the photo fills the mosaic

#### Scenario: Dive with a depth profile
- **WHEN** a dive with no route and no photos is opened from its card, which shows its depth
- **THEN** the page opens with the same depth picture, larger

#### Scenario: Nothing to show
- **WHEN** a manual walk with no route and no photos is opened
- **THEN** the header has no mosaic and opens with the title

### Requirement: Mosaic taps and hidden photos
Tapping the mosaic's map SHALL open the map, and tapping a photo SHALL open the gallery at it. Photos with a warning label SHALL stay blurred until revealed, and a taken-down activity SHALL show none.

#### Scenario: Opening a photo
- **WHEN** the viewer taps the second photo in a ride's mosaic
- **THEN** the gallery opens at that photo

### Requirement: Lead card by sport
The cards SHALL follow the sport's order: on a ride power, heart rate, speed, cadence, elevation; on foot pace, heart rate, elevation, cadence, power; in a swim pace, heart rate, cadence; on a dive depth, tank pressure, temperature, oxygen, heart rate. The first card in that order SHALL be the lead, open when the page opens.

#### Scenario: Ride without power
- **WHEN** a ride with heart rate, speed and elevation but no power is opened
- **THEN** heart rate is the open card and speed and elevation are strips

### Requirement: Card order for other sports
On a ski or snowboard day the cards SHALL follow the order runs, speed, elevation, heart rate; in a sport without a rate the sets, then heart rate; otherwise heart rate, speed, power, elevation, cadence. Sections the order doesn't name SHALL follow in the page's section order.

#### Scenario: Strength
- **WHEN** a weight training session with sets and heart rate is opened
- **THEN** the sets table leads, and heart rate is a strip

### Requirement: Strips
A strip SHALL show, on one line, the card's title, its first headline figure larger than its label, its second headline figure muted, and a sparkline of its first chart line; a heart rate or power strip with zones SHALL show its zone times as a thin bar. A strip SHALL be one control with its card's name, saying whether it is open.

#### Scenario: Heart rate strip
- **WHEN** a ride with heart rate zones is opened and heart rate isn't the lead
- **THEN** its strip shows "Heart rate", the average, the maximum, a sparkline and the zone bar

### Requirement: Tables show five rows
Laps, legs, lengths and sets on the activity page SHALL show their first five rows; with more, a Show all button naming the count SHALL open All data at that table.

#### Scenario: Thirteen laps
- **WHEN** a ride with 13 laps is opened
- **THEN** the laps table shows laps 1 to 5 and "Show all 13 laps", which opens All data at the laps

### Requirement: All data page
All data SHALL show, under a section bar naming the section in view with a Sections button listing its sections, the all stats list, the avg/max table, every row of the laps, legs, lengths and sets tables, and, for a combined activity, which recording each chart's data came from. Its bar SHALL name the activity under its title. Its section bar SHALL show from the top, and it SHALL NOT use a row of chips. Each section SHALL be named by its card's own title, never by a heading over it repeating the section bar. Opened from a Show all, it SHALL start at that table.

#### Scenario: Combined ride
- **WHEN** the viewer opens All data on a ride combined from a bike computer and a heart rate strap's recording
- **THEN** its Sources section names the bike computer's recording for speed and the strap's for heart rate

#### Scenario: Opened at the laps
- **WHEN** the viewer opens All data from a ride's "Show all 13 laps"
- **THEN** it starts at the laps table and its section bar reads "Laps"

### Requirement: Little data
A section with nothing to show SHALL be left out without a placeholder. With three hero figures or fewer, the header SHALL show them in one row, set larger than a full grid's; with none, the header SHALL have no figures.

#### Scenario: Manual walk
- **WHEN** a manual walk with distance, time and pace and no streams is opened
- **THEN** the page shows the header with the three figures in one large row, and the likes and comments block, and no cards or tables

### Requirement: Activity header
The activity page SHALL open with one header on the app's dusk violet, as wide as the page's content area and meeting the bar above it, holding, in order:
- the title, as the page's heading, after the sport's icon (on the web, in the page's heading instead, `ui/web-shell`);
- the author's name, the start, the recording device and the visibility mark;
- the club event, dive site and description lines the page has;
- the hero figures, with no rules between them;
- the story line, when it has items.

The header SHALL never use a place sign's colours. The author's name SHALL open their profile and SHALL NOT be drawn in the brand colour. The owner's recordings, members, combine suggestion, errors and notices SHALL follow the header, outside it.

#### Scenario: A ride
- **WHEN** a viewer opens a public ride titled "Morning Ride", recorded on a Garmin Edge 840 by Alice yesterday at 7:12 AM
- **THEN** the header's title reads "Morning Ride" after the ride icon, its author line names Alice, "Yesterday at 7:12 AM" and "Garmin Edge 840", and it holds the ride's six hero figures

#### Scenario: The author
- **WHEN** the viewer taps Alice's name in the header
- **THEN** Alice's profile opens, and her name is drawn in the header's white, not the brand colour

#### Scenario: Followers only
- **WHEN** an activity visible to followers is opened
- **THEN** the Followers mark shows with the author line

#### Scenario: A combined activity's owner
- **WHEN** the owner opens an activity combined from two recordings
- **THEN** the recordings and Edit show right after the header, before the likes and comments

### Requirement: The header's story
The header's story line SHALL name, in order, its PRs over distances ("5 km PR in 21:40" for one, "10 km, 5 km and 1 mile PRs" for more, longest first, `feed/activity-highlights`), a new hardest send ("New hardest send"), the segment PRs it holds ("2 segment PRs", `segments/personal-marks`), its top 3 leaderboard places ("2nd on Rattler" for one, "2 top 3 places" for more), its first visits to summits and passes ("First time on Mount Olympus" for one, "First time on 2 summits and passes" for more), the segments it has efforts on ("4 segments"), who it was with ("with Bob", or "with Bob and 2 others"), and each goal it met ("Weekly distance goal met", `goals/goal-met-marks`) with a flag icon. An item with nothing to name SHALL be left out, and with no items there SHALL be no story line. Records SHALL have a trophy icon and first visits a summit icon. Tapping segment PRs, places or segments SHALL scroll to the segment efforts, tapping a new hardest send to the Routes card, tapping first visits to the Summits and passes card, and tapping who it was with SHALL scroll to Together with; a distance PR and a met goal SHALL NOT be tappable. A place's medal SHALL be amber, and every other item, PRs and met goals included, in the header's white.

#### Scenario: A ride with PRs and a partner
- **WHEN** a ride with efforts on four segments, two of them PRs, and one partner, Bob, is opened
- **THEN** the story reads "2 segment PRs", "4 segments" and "with Bob"

#### Scenario: Nothing special
- **WHEN** a solo run with no segment efforts is opened
- **THEN** the header has no story line

#### Scenario: Jumping to segments
- **WHEN** the viewer taps "4 segments" in the story
- **THEN** the page scrolls to its segment efforts

#### Scenario: A run that met a goal
- **WHEN** a viewer opens a run with one PR that met its athlete's weekly distance goal
- **THEN** the story reads "1 segment PR" with a trophy, then a flag and "Weekly distance goal met" in white

#### Scenario: A podium place
- **WHEN** a ride's effort on Rattler is a PR and 2nd on the leaderboard the viewer sees
- **THEN** the story reads "1 segment PR" with a trophy in white, "2nd on Rattler" with an amber medal, then its segments

#### Scenario: Only first times
- **WHEN** a ride's seven efforts are all first times
- **THEN** the story reads "7 segments" and names no PRs

#### Scenario: A run with distance PRs
- **WHEN** a run with PRs over 10 km, 5 km and 1 mile and on two segments is opened
- **THEN** the story starts "10 km, 5 km and 1 mile PRs", then "2 segment PRs", each with a trophy in white

#### Scenario: A first summit
- **WHEN** a hike that is a first visit to Mount Olympus is opened
- **THEN** the story reads "First time on Mount Olympus" with a summit icon, and tapping it scrolls to the Summits and passes card

#### Scenario: A hardest send
- **WHEN** a climb with a new hardest send is opened
- **THEN** the story reads "New hardest send" with a trophy, and tapping it scrolls to the Routes card

### Requirement: The bar's title follows the header's
The activity page's bar SHALL show no title while the header's title is on screen, and SHALL show the sport's icon and the title once it has scrolled out of view, as `ui/card-pages`' headline rule says. The title SHALL stay the bar's title for screen readers throughout. In the web shell the header is the page's sky (`ui/web-shell`), so the page names itself once.

#### Scenario: On the web
- **WHEN** alice opens "Afternoon Strength" in the web app
- **THEN** the sky reads "Afternoon Strength" beside the strength icon, with its author line and figures under it, and no other title on the page

#### Scenario: Scrolling down
- **WHEN** a viewer on a phone scrolls a ride until the header's title leaves the screen
- **THEN** the bar shows the ride icon and "Morning Ride"

#### Scenario: Opening the page
- **WHEN** the page first shows with the header's title on screen
- **THEN** the bar shows back and the menu, and no title

### Requirement: Section bar
Below 840dp, once the logbook panel has scrolled out of view, the page SHALL show under its bar a section bar naming the section in view and its place ("Section 2 of 9", "Power") with a Sections button. The button SHALL list the sections the page has: Overview, each card in order, each table, Segments when there are efforts, and All data. The section in view SHALL be marked. Choosing one SHALL scroll to it, opening a strip it names. The page SHALL NOT use a row of chips for this.

#### Scenario: Jumping to laps
- **WHEN** a viewer scrolls a ride past its panel, taps Sections and chooses Laps
- **THEN** the page scrolls to the laps table, and the section bar reads "Laps"

#### Scenario: Before scrolling
- **WHEN** a ride is opened on a phone
- **THEN** no section bar shows until the panel has scrolled away

### Requirement: A wide table keeps its first column
A laps, legs, lengths or sets table whose columns don't fit its width SHALL keep its first column in place while its other columns scroll sideways under it, on every platform, so each row still names its lap, leg, length or set once scrolled. A table whose first column is a wide name (a ski day's runs and lifts) SHALL scroll whole. A table that fits its width SHALL NOT scroll.

#### Scenario: Scrolling a ride's laps on a phone
- **WHEN** the viewer scrolls the 7-column laps table on All data sideways on a phone
- **THEN** the Lap column stays at the leading edge and the Power and Ascent columns come into view beside it

#### Scenario: A table that fits
- **WHEN** a run's laps table fits the card's width
- **THEN** it doesn't scroll and nothing fades at its edges

### Requirement: Summits and passes card
An activity whose view lists summits or passes (`sites/summits`) SHALL show a Summits and passes card after its segments section, or where that section would be. It SHALL list them in the order reached as place rows: the granite swatch with the kind's glyph, the current name, a muted line of its kind and how long into the activity it was reached, and the elevation trailing as value over unit. Tapping a row SHALL open the site. With none, the card SHALL be absent.

#### Scenario: A ridge hike
- **WHEN** a viewer opens a hike whose view lists Timpanogos Saddle, reached 1h 31m in at 3,337 m, then Mount Timpanogos, 1h 52m in at 3,582 m
- **THEN** the card lists the saddle as "Pass · 1h 31m in" with 3,337 m, then the summit as "Summit · 1h 52m in" with 3,582 m

#### Scenario: No summits
- **WHEN** a viewer opens a run whose view lists no summits or passes
- **THEN** the page has no Summits and passes card

#### Scenario: Opening a summit
- **WHEN** the viewer taps Mount Timpanogos in the card
- **THEN** the summit's page opens

### Requirement: A climbing activity's place cards
A climbing activity's page SHALL show, in order where each applies: the Crag card (`sites/crags`), the Routes card (`climbing/route-ticks`), then the Summits and passes card. Each SHALL be shown only from what the viewer was served, so a viewer admitted to Ticks but not to Map sees the Routes card without the Crag card.

#### Scenario: Climb with a crag and ticks
- **WHEN** a follower who may see both the crag visit and the ticks opens a climb
- **THEN** the Crag card comes first, then the Routes card

#### Scenario: Map narrower than Ticks
- **WHEN** a climb has Map Only me and Ticks Followers, and a follower opens it
- **THEN** the page shows the Routes card and no Crag card

### Requirement: Venue card
An activity with a venue visit the viewer may see SHALL show a Venue card above Summits and passes, holding one place row: the steel swatch with the lead facility's glyph, the venue's name, its facilities as the line ("Pool · Ice rink"), and, to the athlete alone, which of their visits there this is trailing as value over label ("14th" over "your session"). Tapping the row SHALL open the venue. With no visible venue visit the card SHALL be absent.

#### Scenario: Own pool swim
- **WHEN** alice opens her 14th swim at Northwest Aquatics
- **THEN** the Venue card shows Northwest Aquatics, "Pool", and "14th" over "your session"

#### Scenario: Someone else's swim
- **WHEN** bob opens the same swim
- **THEN** the row shows nothing trailing

#### Scenario: No venue
- **WHEN** a viewer opens a pool swim with no venue visit
- **THEN** the page has no Venue card

### Requirement: The story names the venue
The panel's story line SHALL name the activity's visible venue first, with a small steel swatch, before the items it already names. The venue SHALL NOT be tappable; the Venue card opens it.

#### Scenario: Swim at a venue with a goal met
- **WHEN** a viewer opens a pool swim at Northwest Aquatics that met its athlete's weekly sessions goal
- **THEN** the story reads "Northwest Aquatics", then a flag and the goal's words

### Requirement: Tapping the effort picture opens its section
Tapping the effort picture on the page SHALL scroll to the section that holds its data and open it when it is a strip. With no such section it SHALL NOT look or act tappable.

#### Scenario: Heart rate
- **WHEN** the viewer taps a yoga session's heart rate picture
- **THEN** the page scrolls to the heart rate card and opens it with its axes and zones

#### Scenario: Sets
- **WHEN** the viewer taps a strength session's sets picture
- **THEN** the page scrolls to the sets table

### Requirement: The effort picture shows before the charts load
The page SHALL draw the effort picture with the activity itself, without waiting for its charts, and it SHALL NOT move or change kind when they arrive.

#### Scenario: Slow connection
- **WHEN** a strength session is opened and its charts are still loading
- **THEN** its sets picture is already shown, and stays as it is once they load

### Requirement: Where the header's picture sits
Below 600dp, a route or photos SHALL lead the header, edge to edge above the title, and an effort picture SHALL follow the figures. From 600dp, the picture SHALL stand beside the words with the header's colour all around it: a mosaic in one frame with rounded corners, an effort picture with none. From 840dp it SHALL stand over the trailing column, its edges on that column's. The frame SHALL be as tall as the words, from 270dp to 360dp.

#### Scenario: Ride on a phone
- **WHEN** a ride with a route and photos is opened on a phone
- **THEN** its mosaic runs edge to edge above its title

#### Scenario: Strength on a phone
- **WHEN** a strength workout with sets and no photos is opened on a phone
- **THEN** its title and figures come first, and its sets picture follows them, still on violet

### Requirement: The header reads in light and dark
The header SHALL use the same dusk ground, white text and light violet marks in light and dark, and its text SHALL meet a contrast of 4.5:1. A map in it SHALL follow the app's light or dark basemap, with the route in that basemap's colour.

#### Scenario: Light mode
- **WHEN** a ride with a route is opened in light mode
- **THEN** the header is dusk violet with white text, and its map is the light basemap with the brand violet route

### Requirement: Only the activity page has the violet header
No other page SHALL open on the activity header's violet: a feed item, a place, a gear item and a goal open on the page's own ground, or on the sign or sky they already have.

#### Scenario: The same activity in the feed
- **WHEN** a ride is listed in the feed
- **THEN** its figures sit on the page's ground, not on violet

### Requirement: A chart stands on a panel
On the activity page, a chart SHALL be drawn on a soft grey panel with rounded corners, a step darker than the page in light and a step lighter in dark, its axis labels inside it. Its title and figures SHALL stay on the page above it. A closed strip's small line, zone bars, tables and the header's picture SHALL have no panel.

#### Scenario: Power in light
- **WHEN** a ride's Power chart is open in the light theme
- **THEN** "Power" and its average sit on the page, and the line and its axes on a grey panel under them

#### Scenario: Closed strip
- **WHEN** the Elevation strip is closed
- **THEN** its small line sits on the page with no panel

### Requirement: An upright photo in the frame keeps its shape
In the frame, a photo taller than it is wide that is the only one SHALL show whole, at its own shape:
- beside a map or an effort picture, which takes the rest of the frame and never less than two fifths of it;
- alone, at the frame's trailing edge, with nothing drawn in the space beside it.

#### Scenario: Map and one portrait photo
- **WHEN** a ride with a route and one 3:4 photo is opened in a 1280dp-wide window
- **THEN** the photo shows whole at the frame's trailing end and the map fills the rest of the frame

#### Scenario: One portrait photo and no map
- **WHEN** a dive with one 3:4 photo and nothing else to picture is opened in that window
- **THEN** the photo shows whole at the header's trailing edge, with the header's violet beside it
