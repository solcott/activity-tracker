## ADDED Requirements

### Requirement: The segment form is strips with a publish bar
On Android, iOS and desktop the form SHALL show the route on a map in a card with the chosen stretch highlighted and its length and start under the map, then strips for Stretch (open at first, with its two-thumb slider), Name and Who sees it, and a bar at the bottom (wide, atop a pane beside the map) saying the line and name will be public, with the one Publish. Duplicates, the allowance reached and a failed check or publish SHALL sit above the strips.

#### Scenario: Ready to publish
- **WHEN** alice has chosen a valid stretch and named it Ridge climb
- **THEN** the bar reads "Publishes the segment" with Publish available, and the top bar offers only Back

## MODIFIED Requirements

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
