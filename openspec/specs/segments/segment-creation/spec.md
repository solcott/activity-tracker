# segments/segment-creation Specification

## Purpose

Lets athletes create segments in the app from their own activities. Covers which activities and stretches qualify, the duplicate check and daily allowance shown before publishing, and what the public segment record may reveal about the activity it came from.

## Requirements

### Requirement: Segments are created from one's own activities
The app SHALL offer to create a segment only on the signed-in athlete's own activity, and only when the activity has a full track and its sport has a sport group. The segment's sport group SHALL be the activity's, and its kind SHALL be `run`. The app SHALL NOT offer to create a lift, to draw a segment freehand or to trace one from another athlete's activity. A track that can't be read SHALL NOT be treated as no track: creation SHALL say it couldn't load the route and offer to try again.

#### Scenario: Own outdoor ride
- **WHEN** an athlete opens their own ride that has a track
- **THEN** the app offers to create a segment from it, in the `ride` group

#### Scenario: Someone else's activity
- **WHEN** an athlete opens a followed athlete's run
- **THEN** the app doesn't offer to create a segment

#### Scenario: Activity without a sport group
- **WHEN** an athlete opens their own treadmill run or indoor ride
- **THEN** the app doesn't offer to create a segment

#### Scenario: Resort ski day
- **WHEN** an athlete opens their own resort ski day that has a track
- **THEN** the app offers to create a segment from it, in the `alpine` group, of kind `run`

#### Scenario: Track can't be read
- **WHEN** an athlete creates a segment from their own ride and its track can't be read because the device is offline
- **THEN** the screen says it couldn't load the route because the server couldn't be reached and offers to try again, not that the ride has no route

### Requirement: A segment's line stays outside the athlete's privacy zones
The athlete SHALL choose a start and an end along their activity's track as cut by their privacy zones and hide-start/end distance, and the segment's line SHALL be the track between them. The line SHALL NOT include any point inside a zone or within the hidden ends, and SHALL NOT span a gap where the cut track is broken. The app SHALL NOT offer creation while it can't read the athlete's zones, and SHALL say why and offer to try again.

#### Scenario: Stretch away from home
- **WHEN** an athlete picks a 2 km climb that lies outside their zones
- **THEN** the segment's line follows their track over that climb

#### Scenario: Stretch across a zone
- **WHEN** an athlete's chosen start and end lie on either side of one of their privacy zones
- **THEN** the app refuses the selection and says the stretch crosses a privacy zone

#### Scenario: Zones unreadable
- **WHEN** the app can't read the athlete's privacy zones in this session
- **THEN** it doesn't offer to create a segment, says it couldn't load their privacy zones and why, and offers to try again

#### Scenario: Zones readable on retry
- **WHEN** the athlete tries again once their zones can be read
- **THEN** the screen shows that it is loading, then the route as their zones cut it, ready to choose a stretch

### Requirement: The app warns that a segment is public
Before publishing, the app SHALL tell the athlete that the segment's line and name will be public, whatever the activity's visibility. The segment SHALL name its source activity only when the activity and its Map category are both Public. Otherwise it SHALL name none.

#### Scenario: Followers-only activity
- **WHEN** an athlete creates a segment from a Followers run
- **THEN** the app warns that the line will be public, and the published segment doesn't name the run

#### Scenario: Public activity
- **WHEN** an athlete creates a segment from a Public ride whose Map category is Public
- **THEN** the published segment names the ride as its source

### Requirement: Selections shorter than the minimum are refused
The app SHALL refuse a selection shorter than its sport group's minimum segment length (500 m for `ride`, 200 m for every other group) or longer than 50 km, and SHALL say why.

#### Scenario: Short ride stretch
- **WHEN** an athlete selects 350 m of a ride
- **THEN** the app refuses it and says ride segments must be at least 500 m

#### Scenario: Short run stretch
- **WHEN** an athlete selects 350 m of a run
- **THEN** the app accepts the selection

### Requirement: Duplicates are offered instead of published
Before publishing, the app SHALL ask the AppView whether the line duplicates an existing proposed or active segment of the same sport group. If it does, the app SHALL show the existing segment, let the athlete open it, and SHALL NOT publish the new one. If the check can't be made, the app SHALL NOT publish and SHALL let the athlete retry.

#### Scenario: Same climb exists
- **WHEN** an athlete selects a climb that another athlete already made a ride segment of
- **THEN** the app shows that segment and doesn't publish a new one

#### Scenario: Offline
- **WHEN** the duplicate check fails because the device is offline
- **THEN** the app shows an error with a retry, and publishes nothing

### Requirement: The daily allowance is shown before publishing
The duplicate check SHALL also report how many more segments the athlete may create in the current 24 hours. When none are left, the app SHALL say so and SHALL NOT publish.

#### Scenario: Limit reached
- **WHEN** an athlete who created 10 segments in the past 24 hours tries to create another
- **THEN** the app says they've reached today's limit and publishes nothing

### Requirement: A created segment is queued like other writes
Publishing SHALL queue the `feed.segment` record, with `source` `athlete`, a licence of `CC0-1.0`, the chosen name and the line, in the athlete's repo through the outbox. The app SHALL then return to the activity and confirm that the segment was created and will appear once processed.

#### Scenario: Segment published
- **WHEN** an athlete names a selection "Mill Hill climb" and publishes it
- **THEN** their repo gets a `feed.segment` with that name and line, and the app returns to the activity with a confirmation

#### Scenario: Matched later
- **WHEN** the AppView has indexed the new segment and matched the athlete's activity against it
- **THEN** the activity's segments list shows the effort, marked as proposed

### Requirement: Creating a segment is native on iOS
On iOS creating a segment SHALL be drawn natively as the shared form is: the route as the athlete's privacy zones leave it on a map with the chosen stretch highlighted, the Stretch strip with a slider with two ends, what the stretch is or why it can't be a segment, the Name and Who sees it strips, any duplicates to open, the allowance reached and a failed check or publish. When no segment can be made from the activity it SHALL say why instead. Its loading SHALL follow `ui/content-loading`.

#### Scenario: Moving the stretch
- **WHEN** alice drags the slider's end along her ride's route
- **THEN** the highlighted stretch on the map follows it, the map stays framed on the whole route, and the length under the map and on the strip changes

#### Scenario: Too short
- **WHEN** alice narrows the stretch below her sport group's minimum
- **THEN** the Stretch strip says so in red and Publish is disabled

#### Scenario: A duplicate
- **WHEN** Publish finds that the stretch duplicates an existing segment
- **THEN** the form lists it at the top, and tapping it opens that segment

### Requirement: The native form publishes from its bar
The native create-segment form SHALL offer Publish in its bottom publish bar, never the top bar, enabled only when the stretch can be a segment, it is named and nothing is pending, and SHALL show progress there while publishing.

#### Scenario: Unnamed
- **WHEN** alice has chosen a valid stretch but typed no name
- **THEN** Publish is disabled until she types one, and the bar says to name it

### Requirement: The segment form is strips with a publish bar
On Android, iOS and desktop the form SHALL show the route on a map in a card with the chosen stretch highlighted and its length and start under the map, then strips for Stretch (open at first, with its two-thumb slider), Name and Who sees it, and a bar at the bottom (wide, atop a pane beside the map) saying the line and name will be public, with the one Publish. Duplicates, the allowance reached and a failed check or publish SHALL sit above the strips.

#### Scenario: Ready to publish
- **WHEN** alice has chosen a valid stretch and named it Ridge climb
- **THEN** the bar reads "Publishes the segment" with Publish available, and the top bar offers only Back
