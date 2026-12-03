## ADDED Requirements

### Requirement: Combine candidates show how they overlap
The combine picker SHALL draw each candidate with a two-lane time bar on one axis for the whole list: this activity's span in one lane and the candidate's in the other, with when they overlap, or that they don't and how far apart they start, in words under it. The bar SHALL be decorative to screen readers, which read the words.

#### Scenario: A watch recording of the same ride
- **WHEN** alice opens Combine on her 7:12 to 8:31 AM ride and her watch recorded 7:10 to 8:15 AM
- **THEN** the watch's row shows the two lanes overlapping and reads "Overlaps 7:12 AM to 8:15 AM"

#### Scenario: A walk after the ride
- **WHEN** her walk started at 9:02 AM
- **THEN** its row shows no overlap and reads that it starts 31 min after the ride ends

### Requirement: Combining returns to the combined activity's page
After combining, the athlete SHALL land on the combined activity's page, with the pages they came through (the picker, Edit activity when it was opened from there, and the page of the activity combined) gone from the way back.

#### Scenario: Combined from Edit
- **WHEN** alice opens Combine from Edit and picks her watch recording
- **THEN** she lands on the combined activity's page, and Back goes where she was before opening the ride

## MODIFIED Requirements

### Requirement: The combine picker is native on iOS
On iOS the combine picker SHALL be a native list under the system's bar: the explanation as one line with More, then each candidate with its type's icon, title, start and length, device, and its overlap with this activity as two lanes and in words, a tap on its Combine combining it with a spinner on that row while the others wait, why combining failed, and a message when there is none to combine with; its loading and failures as `ui/content-loading` says.

#### Scenario: Picking
- **WHEN** an athlete on iOS taps a candidate in the combine picker
- **THEN** that row shows a spinner, the other rows can't be tapped, and the two activities are combined

#### Scenario: Nothing to combine
- **WHEN** the athlete has no other activity within 12 hours
- **THEN** the picker says there is none to combine with
