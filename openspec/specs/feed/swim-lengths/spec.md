# feed/swim-lengths Specification

## Purpose

Keeps a pool swim's pool length and each length it records (stroke, stroke count and time), and shows them on the swim's page, so an imported swim keeps more than its session totals.

## Requirements

### Requirement: Pool length is published
A pool swim imported from FIT SHALL publish its pool length on the activity record, at the activity's visibility, in the file's unit converted to centimeters.

#### Scenario: 25 m pool
- **WHEN** an athlete imports a FIT pool swim whose session's pool length is 25 m
- **THEN** the published activity's pool length is 2500 cm

#### Scenario: 25 yd pool
- **WHEN** an athlete imports a FIT pool swim whose pool length is 25 yards
- **THEN** the published activity's pool length is 2286 cm

#### Scenario: Open water swim
- **WHEN** an athlete imports a FIT open water swim
- **THEN** the published activity has no pool length

### Requirement: Lengths are kept
A pool swim imported from FIT SHALL store each length it records, in order, with its start, elapsed time, stroke type and stroke count, and whether it was a rest. Lengths SHALL be stored with the streams, at their visibility. Stroke types SHALL be an open set, so a stroke the app doesn't know is kept as recorded.

#### Scenario: Mixed strokes
- **WHEN** an athlete imports a FIT pool swim of 40 lengths, 36 freestyle and 4 breaststroke
- **THEN** its streams hold 40 lengths in order, each with its own time, stroke and stroke count

#### Scenario: Rest between sets
- **WHEN** an athlete imports a FIT pool swim with an idle length between two sets
- **THEN** the idle length is stored as a rest, with its time and no stroke

#### Scenario: Swim recorded without lengths
- **WHEN** an athlete imports a FIT pool swim with no length messages
- **THEN** its streams hold no lengths

### Requirement: Swim page shows lengths
A pool swim's page SHALL show its pool length among its stats, to viewers the activity admits, and a lengths table, to viewers the streams admit. Each row SHALL show the length's number, stroke, time, stroke count and SWOLF (its time in seconds plus its stroke count). Rest lengths SHALL show their time and no SWOLF.

#### Scenario: Viewer who may see streams
- **WHEN** a viewer who may see the streams opens a pool swim with lengths stored
- **THEN** its stats show the pool length and a lengths table lists each length with its SWOLF

#### Scenario: Viewer who may not see streams
- **WHEN** a viewer opens a Public pool swim whose streams are Only me
- **THEN** its stats show the pool length and no lengths table is shown

### Requirement: Older swims are unchanged
Swims imported before lengths were kept SHALL show as before, with no pool length or lengths table, and SHALL NOT be backfilled.

#### Scenario: Swim imported earlier
- **WHEN** a viewer opens a pool swim imported before lengths were kept
- **THEN** its page shows the stats it showed before and no lengths table

### Requirement: Pool length and lengths may be typed
A pool swim's pool length and number of lengths SHALL be allowed to come from its athlete, with no recorded lengths behind them, and SHALL be as visible as the activity. A swim with a typed number SHALL show no lengths table and no lengths picture.

#### Scenario: Typed swim's page
- **WHEN** bob opens alice's Public swim typed as 64 lengths of 25 yd
- **THEN** its stats show a 25 yd pool and 64 lengths, with no lengths table and no lengths picture

### Requirement: Swim page shows the number of lengths
A pool swim's page SHALL show its number of lengths beside its pool length, to viewers the activity admits, whenever the activity holds one.

#### Scenario: Imported swim
- **WHEN** a viewer opens an imported swim of 40 lengths and two rests in a 25 m pool
- **THEN** its stats show a 25 m pool and 40 lengths

### Requirement: Recorded lengths decide the number
When a swim has recorded lengths, its number of lengths SHALL be counted from them, rests left out. With none, saving the swim or changing who sees it SHALL keep the number it has.

#### Scenario: Typed number and a new audience
- **WHEN** alice changes a swim with a typed number of 64 from Public to Followers
- **THEN** a follower's page still shows 64 lengths

#### Scenario: Recorded swim trimmed
- **WHEN** alice trims the last 4 of 40 recorded lengths off a swim
- **THEN** its page shows 36 lengths

### Requirement: Changed lengths drop the old picture
Changing the number of lengths or the pool length of a manual entry that holds a lengths picture SHALL remove that picture.

#### Scenario: Copy from an invite
- **WHEN** bob corrects the number of lengths on his copy of alice's recorded swim, which shows her lengths picture
- **THEN** his copy shows the new number and no lengths picture

### Requirement: Lengths may differ from the file's
A recorded swim's lengths and pool length SHALL be allowed to differ from its file's once its athlete corrected them (`feed/length-editor`). The recorded ones SHALL then be kept: the lengths at the lengths' visibility, and the pool length at the activity's. The page's table, picture and stats SHALL show the corrected ones.

#### Scenario: Corrected swim's page
- **WHEN** bob opens alice's Public swim of 60 recorded lengths, corrected to 62
- **THEN** its stats and table show 62 lengths

#### Scenario: Never corrected
- **WHEN** alice imports a swim and corrects nothing
- **THEN** it keeps no second set of lengths
