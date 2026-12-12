# Spec Delta

## ADDED Requirements

### Requirement: Android phones navigate from a dusk bar
On Android in a window under 600dp wide, the shell SHALL show an attached navigation bar across the window's foot on dusk, with no shadow: Feed, Search, Clubs and You (the athlete's avatar), each with its label. The selected destination SHALL be a violet pill with its icon and label in white, the others white at reduced emphasis. In dark mode the bar SHALL be the deeper attached dusk. The bar's dusk SHALL run under the system's gesture or button bar. Its top edge SHALL carry no week mark.

#### Scenario: A phone's feed
- **WHEN** the athlete opens the feed on an Android phone
- **THEN** a dusk bar at the foot shows Feed, Search, Clubs and their avatar as You, with Feed in a violet pill

#### Scenario: Gesture navigation
- **WHEN** the phone uses gesture navigation
- **THEN** the bar's dusk continues under the gesture handle to the screen's edge

### Requirement: The pill moves as Material's own
Choosing another destination SHALL move the selection with Material 3's navigation bar and rail motion: the old pill fades as the new one grows from its centre. With reduced motion on, the selection SHALL change at once.

#### Scenario: Feed to Clubs
- **WHEN** the athlete taps Clubs on the feed
- **THEN** Feed's pill fades while Clubs' grows in place, and Clubs' first page shows

### Requirement: Add floats above the phone's bar
On an Android phone the shell's Add SHALL be the violet Add (Material 3 Expressive's toggle FAB, read aloud as Add activity) above the bar at the right, on every page that shows the bar, opening Add's choices as the FAB menu (`app-shell-foundation`). It SHALL hide while the page scrolls down and come back on any scroll up or when the page can't scroll further. Pages SHALL leave room at the end of their content so their last item can scroll clear of Add. A page with a bottom bar of its own (a Save bar, a comment field) SHALL hold the window's foot, and Add SHALL step aside while it shows.

#### Scenario: Reading the feed
- **WHEN** the athlete scrolls down the feed
- **THEN** Add slides away, and it returns as soon as they scroll up a little

#### Scenario: The end of a list
- **WHEN** the athlete scrolls to the last card of a profile's activities
- **THEN** the card's action row is clear of Add

#### Scenario: A tab with nothing to scroll
- **WHEN** the athlete opens a club with two members
- **THEN** Add shows above the bar

### Requirement: Android tablets navigate from a dusk rail
On Android in a window from 600dp wide, the shell SHALL show Material 3 Expressive's collapsed navigation rail, 96dp wide and the window's full height on dusk, with no shadow: Add as a 56dp violet button at its top opening Add's choices as the FAB menu beside it, then Feed, Search, Clubs and You with their labels, the selected one a violet pill. In dark mode the rail SHALL be the deeper attached dusk. The rail SHALL carry no week; the Your week card is the week. The rail SHALL sit inside the display cutout and the system bars.

#### Scenario: A tablet upright
- **WHEN** the athlete opens the feed on an 800dp-wide tablet
- **THEN** a 96dp dusk rail runs down the left edge with Add at its top and Feed selected, and the Your week card spans the feed's top beside it

#### Scenario: Add from the rail
- **WHEN** the athlete taps the rail's Add on a tablet that can record
- **THEN** Record, Manual activity and Import a file open beside it

### Requirement: The bar and rail step aside
Full-screen flows (`TopLevelDestination.FullScreenFlows`) SHALL show neither the bar, the rail nor Add. While the on-screen keyboard is open on a phone the bar and Add SHALL hide, so the page's field sits just above the keyboard.

#### Scenario: Recording
- **WHEN** the athlete opens Record from Add
- **THEN** the recording screen fills the window with no bar and no Add

#### Scenario: Typing a comment
- **WHEN** the athlete focuses the comment field on a phone
- **THEN** the bar and Add hide and the field sits above the keyboard
