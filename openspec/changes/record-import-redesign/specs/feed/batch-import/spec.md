# Spec Delta

## ADDED Requirements

### Requirement: The batch form shows a month grid
The batch form SHALL show a month grid over its list, one month at a time with the months that hold activities a step apart. Each day SHALL be marked for its activities, new ones and duplicates marked differently by shape, not colour alone. Every activity SHALL be listed by default.

#### Scenario: September of a Garmin export
- **WHEN** an athlete imports an export whose September holds 12 new rides and one duplicate on the 17th
- **THEN** the grid shows September with a mark on each ride's day, the 17th marked as a duplicate, and the list shows every activity of the batch

### Requirement: A date range filters the batch
Tapping two days on the grid SHALL filter the list to the activities between them, inclusive, and say how many of the batch are shown. A chip naming the range SHALL clear it, as SHALL Show all. The range SHALL combine with the All, New and Duplicates filter. Select or deselect all and one action for many duplicates SHALL apply to what both filters show, and saving SHALL save every selected activity, shown or not.

#### Scenario: One week
- **WHEN** an athlete taps Sep 17 and Sep 21
- **THEN** the list shows the 4 activities in that range and says 4 of 14 are shown

#### Scenario: Clearing the range
- **WHEN** the athlete taps the range chip's clear control
- **THEN** every activity is listed again

#### Scenario: Saving while filtered
- **WHEN** the athlete saves with the list filtered to one week
- **THEN** every selected activity of the batch is saved, not only the week's

### Requirement: Duplicates lead the batch form
When a batch holds duplicates, the batch form SHALL say how many need a look above the grid, with an action that filters the list to duplicates. Filtered to duplicates, each row SHALL show the activity beside what it repeats, why it's a duplicate (an exact copy, the same activity on another device, recorded twice in this batch, or hours apart without a time zone), and its Ignore, Import anyway and Combine choice with the current one shown.

#### Scenario: Three duplicates
- **WHEN** a batch holds an exact copy, a ride recorded on another device and an activity recorded twice in the batch
- **THEN** the form says 3 duplicates need a look, and reviewing them shows each beside its match with its reason and choice

### Requirement: The save action says what saving does
The batch form's save action SHALL say how many activities saving will save and, of those, how many are new and how many will be combined, and how many duplicates will be ignored. It SHALL change as the athlete changes selections and choices.

#### Scenario: Changing one choice
- **WHEN** a batch would save 11 new and combine 2, ignoring 1, and the athlete sets the ignored one to Import anyway
- **THEN** the save action says 14 to save: 12 new and 2 combined
