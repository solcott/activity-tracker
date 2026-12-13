# Spec Delta

## ADDED Requirements

### Requirement: The Trail page lists what's along the way
When a path has amenities along it (`places/amenities`), the Trail page SHALL show an "Along the way" card with their count after the Conditions card and the official photo and description, before Trail details: its first five rows in order along the path, then "Show all" with the count, which shows the rest. A path with none SHALL have no card. iOS SHALL draw it natively.

#### Scenario: Trail with eight amenities
- **WHEN** a viewer opens a trail with a trailhead, two water points, a viewpoint, a hut, toilets and two car parks along it
- **THEN** after its description the sheet shows "Along the way · 8" with the first five rows in order from the start and "Show all 8"

#### Scenario: Show all
- **WHEN** the viewer taps "Show all 8"
- **THEN** the card lists all eight rows and offers no further control

#### Scenario: Nothing along the trail
- **WHEN** a viewer opens a trail with no amenities along it
- **THEN** the sheet has no Along the way card and lays out as before

#### Scenario: Amenities still loading or failed
- **WHEN** the trail's amenities haven't loaded yet, or couldn't be loaded
- **THEN** the page shows everything else as before, with no card and no error for the card

### Requirement: The Trail page's map shows its amenities
The Trail page's map SHALL draw the path's amenities as amenity marks (`places/amenities`), and the map and the Along the way card SHALL share one selection with the page's segment rows: selecting an amenity clears a selected segment row, and selecting a segment row closes a selected amenity. Selecting a row in a folded part of the card SHALL first show all rows.

#### Scenario: Selecting a mark
- **WHEN** a viewer zoomed in on the trail's map taps a water mark that is the seventh row
- **THEN** the card shows all its rows, scrolls the seventh into view and opens it

#### Scenario: Selecting a segment after an amenity
- **WHEN** an amenity row is open and the viewer selects a segment row
- **THEN** the amenity row closes and the segment's line is selected as before
