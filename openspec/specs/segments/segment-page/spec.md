# segment-page Specification

## Purpose
The Segment page as a whole: what it shows and in what order, so a visitor reads the segment's name, its figures and who owns it before the details, on every platform alike.

## Requirements

### Requirement: The Segment page shows its parts in one order
The Segment page's sheet (`ui/card-pages`) SHALL show, top to bottom: the sign, the sport and direction choices, the boards row, the viewer's efforts, Conditions (`segments/trail-reports`), the profile, Along the way (`places/amenities`), Trail details, the names, and a footer with the creator and data credit. A part with nothing to show SHALL be left out without a placeholder. The bar SHALL hold back and Star with no title.

#### Scenario: Active ride segment
- **WHEN** a viewer opens an active ride segment with a profile, current conditions, a Mayor and trail details
- **THEN** the sheet shows the sign, the choices, the Leaderboard and Mayor cards, the efforts, the Conditions card, the profile, Trail details and the names, in that order, with the creator and credit last

#### Scenario: Segment with nothing optional
- **WHEN** a viewer opens a proposed segment with no elevation, no profile, no reports, no trail details and no segment group
- **THEN** the sheet shows the sign with the length, the names, the efforts and the footer, with no empty cards

#### Scenario: Ski lift
- **WHEN** a viewer opens a ski lift segment with current conditions
- **THEN** the sheet shows the sign, then the Conditions card, with no boards row

#### Scenario: Segment with amenities
- **WHEN** a viewer opens a segment with a profile and two amenities along it
- **THEN** the Along the way card follows the profile and comes before Trail details

### Requirement: The heading names the segment and its trails
The segment's sign SHALL show its kind and its trail rating's level in the kicker line, such as "Ride · Intermediate" or "Ski lift", its status as a status badge unless it is active, its current name, and its original name under it when a community name replaced it. Under the name it SHALL show "on" and the name of each trail or road the segment lies on, each opening that trail's page. A trail whose name hasn't loaded or failed to SHALL be left out.

#### Scenario: Segment on one trail
- **WHEN** a viewer opens Hogback Climb, an active Difficult ride segment on Hogback Ridge Trail
- **THEN** the sign reads "Ride · Difficult", no status badge, "Hogback Climb" and "on Hogback Ridge Trail", and tapping the trail's name opens its Trail page

#### Scenario: Unrated segment
- **WHEN** a viewer opens an athlete's ride segment with no rating
- **THEN** the kicker reads "Ride" and the sign shows no rating tile

#### Scenario: Athlete's segment on no trail
- **WHEN** a viewer opens a segment that lies on no trail or road
- **THEN** the sign shows no "on" line

#### Scenario: Renamed segment
- **WHEN** a viewer opens a segment whose community name replaced its original name
- **THEN** the sign shows the current name and, under it, the original

#### Scenario: Proposed segment
- **WHEN** a viewer opens a proposed ride segment
- **THEN** the sign shows a Proposed status badge, and the page says that proposed segments become active once enough athletes have done them

### Requirement: The figure row
The sign SHALL show the segment's length, gain, average grade and maximum grade side by side as Stat Blocks, each with its label, in the viewer's units, and the loss with the gain. A figure the segment lacks SHALL be left out, and the rest SHALL share the row.

#### Scenario: All four figures
- **WHEN** a viewer using metric units opens a 2.4 km segment with gain 212 m, average grade 8% and maximum grade 14%
- **THEN** the sign's figures read 2.4 km Distance, 212 m Gain, 8% Avg grade and 14% Max grade

#### Scenario: No elevation
- **WHEN** a viewer opens a segment whose view has no elevation
- **THEN** the sign shows the length alone

### Requirement: The boards row
On an `active` segment that isn't a lift, a `snowmobile` or `sled` segment or an unranked track (`segments/lap-tracks`), the page SHALL show the Leaderboard and Mayor cards side by side in one row, one under the other when the page is too narrow. When only one has anything to show, it SHALL fill the row. On any other segment the row SHALL be absent. On a ranked track the Leaderboard card SHALL read "Best laps", its leader's lap to the tenth.

#### Scenario: Both cards
- **WHEN** a viewer opens an active run whose leaderboard and Mayors board have both loaded
- **THEN** the Leaderboard and Mayor cards show side by side

#### Scenario: Mayor failed to load
- **WHEN** the Mayors board fails to load on an active segment and the leaderboard loads
- **THEN** the Leaderboard card shows alone across the row

#### Scenario: Lift
- **WHEN** a viewer opens a ski lift segment
- **THEN** the page shows no boards row

#### Scenario: Snowmobile corridor
- **WHEN** a viewer opens an active `snowmobile` segment
- **THEN** the page shows no boards row

#### Scenario: Sled run
- **WHEN** a viewer opens an active `sled` segment
- **THEN** the page shows no boards row

#### Scenario: Short running track
- **WHEN** a viewer opens an active 400 m running track
- **THEN** the page shows no boards row

#### Scenario: Ranked cycle circuit
- **WHEN** a viewer opens an active 2.1 km cycle circuit led by a 2:58.1 lap
- **THEN** the boards row shows "Best laps" with the leader and 2:58.1, beside the Mayor card

### Requirement: The native Segment page keeps the same order
On iOS the native Segment page SHALL show the same sign and parts in the same order and words as the shared page, its sheet SwiftUI's own over the native map, with the system's own bar and controls.

#### Scenario: Active segment on iOS
- **WHEN** a viewer opens an active ride segment with current conditions and a Mayor on iOS
- **THEN** the native page shows the map and, in its sheet, the sign, choices, Leaderboard and Mayor cards, efforts, Conditions, profile, Trail details and names, in the shared page's order

### Requirement: The Segment page names its steward
A segment within an approved stewardship SHALL show "Looked after by <club>" under its name with the club's avatar and domain badge, opening the club. Its Conditions card SHALL lead with the steward's status and source, then its notice, when it has them.

#### Scenario: Stewarded segment
- **WHEN** a viewer opens Lower Loop, closed by Draper Trail Alliance until May 3
- **THEN** the page reads "Looked after by Draper Trail Alliance ✓ drapertrails.org", and the card leads with "Closed until May 3 · Per Draper Trail Alliance"

### Requirement: The Segment page's sheet rests on the boards
The Segment page's sheet SHALL rest low with the sign showing, halfway where it opens, or over the whole map, and SHALL open halfway with the sign and the boards row in view on a phone. Its map SHALL frame the segment in the part the resting sheet leaves open. From an expanded width the sheet's parts SHALL sit in a pane beside the map, the sign at the pane's head.

#### Scenario: Opening on a phone
- **WHEN** a viewer opens an active segment on a phone
- **THEN** the sheet rests halfway with the sign and the Leaderboard card in view, and the segment's line is framed above it

#### Scenario: Wide window
- **WHEN** a viewer opens the segment in an expanded window
- **THEN** the map fills the window beside a pane headed by the sign

### Requirement: Set a time goal from the Segment page
On a segment that isn't a lift or a track, the viewer's efforts part SHALL end with Set a time goal for the signed-in athlete, opening the new goal form as a segment time mark for this segment. While the athlete has a current segment time mark for this segment, it SHALL instead show that goal and its current value ("Your goal: under 4:00 · Best 4:05"), opening the goal's page. No other viewer SHALL see the athlete's goal there.

#### Scenario: Setting a goal from the segment
- **WHEN** the athlete taps Set a time goal on Ridge Trail
- **THEN** the new goal form opens as a segment time mark for Ridge Trail with "Your best" under the target

#### Scenario: A goal already set
- **WHEN** the athlete with "Ridge Trail under 4:00" at a best of 4:05 opens Ridge Trail
- **THEN** its efforts part ends with "Your goal: under 4:00 · Best 4:05", opening the goal

#### Scenario: A lift
- **WHEN** the athlete opens a ski lift segment
- **THEN** the page offers no Set a time goal

#### Scenario: A track
- **WHEN** the athlete opens a cycle circuit
- **THEN** the page offers no Set a time goal

### Requirement: A snowmobile segment says its rides aren't ranked
On a `snowmobile` segment, the viewer's efforts part SHALL list the signed-in athlete's own rides as on any segment, with no rank or fastest mark, and SHALL end with the line "Snowmobile rides aren't ranked." The native Segment page SHALL show the same.

#### Scenario: Own rides
- **WHEN** an athlete with two rides on Corridor 7 opens that `snowmobile` segment
- **THEN** its efforts part lists both rides by date and time, then "Snowmobile rides aren't ranked."

#### Scenario: No rides yet
- **WHEN** a viewer with no rides on it opens a `snowmobile` segment
- **THEN** its efforts part shows only "Snowmobile rides aren't ranked."

### Requirement: A sled run offers no efforts part
On a `sled` segment the page SHALL leave out the viewer's efforts part and Set a time goal, since no activity type matches it.

#### Scenario: Sled run page
- **WHEN** the athlete opens an active `sled` segment
- **THEN** the sheet shows the sign, then its other parts, with no efforts part and no Set a time goal

### Requirement: The Segment page lists what's along the way
When a segment has amenities along it (`places/amenities`), the Segment page SHALL show the Along the way card as the Trail page does, its distances measured from the segment's start in its direction, and its map SHALL draw their marks and share the card's selection. A segment with none SHALL have no card, and the sheet's lead card SHALL be unchanged. iOS SHALL draw it natively.

#### Scenario: Water partway up a climb
- **WHEN** a viewer using miles opens a 2.1 mi climb with a water point 0.8 mi from its start and a viewpoint at its top
- **THEN** the card lists the water with "0.8" over "mi in" and the viewpoint with End

#### Scenario: Sheet still rests on the boards
- **WHEN** a viewer opens a segment with a leaderboard and amenities
- **THEN** the sheet opens on the boards, as it does without amenities

### Requirement: The Segment page lists a river segment's rapids
When a `paddle` segment has rapids along it (`places/amenities`), the Segment page SHALL show the Rapids card as the Trail page does, after the profile and before Along the way, its distances measured from the segment's start, and SHALL leave rapids out of Along the way. Its map SHALL draw their class marks and share the card's selection. The sheet's lead card SHALL be unchanged. iOS SHALL draw it natively.

#### Scenario: Segment through the canyon
- **WHEN** a viewer opens a 4 mi segment of Westwater Canyon with Funnel Falls 1.2 mi in and Skull 1.9 mi in
- **THEN** after the profile the sheet shows "Rapids · 2" with Funnel Falls and Skull in order, and the sheet opens on the boards as before
