# ui/app-shell Specification

## MODIFIED Requirements

### Requirement: Add floats above the phone's bar
On an Android phone the shell's Add SHALL be the violet Add (Material 3 Expressive's toggle FAB, read aloud as Add activity) above the bar at the right, on every page that shows the bar, opening Add's choices as the FAB menu (`app-shell-foundation`). It SHALL hide while the page scrolls down and come back on any scroll up or when the page can't scroll further. Pages SHALL leave room at the end of their content so their last item can scroll clear of Add. A page with a bottom bar of its own (a Save bar, a comment field) SHALL hold the window's foot, and Add SHALL step aside while it shows, as it SHALL on Explore, whose sheet holds the foot of the page.

#### Scenario: Reading the feed
- **WHEN** the athlete scrolls down the feed
- **THEN** Add slides away, and it returns as soon as they scroll up a little

#### Scenario: The end of a list
- **WHEN** the athlete scrolls to the last card of a profile's activities
- **THEN** the card's action row is clear of Add

#### Scenario: A tab with nothing to scroll
- **WHEN** the athlete opens a club with two members
- **THEN** Add shows above the bar

### Requirement: Desktop navigates from an inset dusk panel
On desktop the shell SHALL show a dusk sidebar panel, rounded and inset 10dp from the window's edges: Feed, Explore, Clubs and You in 32dp rows with the selected one a violet pill, then a Your clubs section listing the athlete's clubs with their logos and names, each opening the club's page on the Clubs tab. A club whose discussions have threads that moved since the athlete last opened its Discussions on this computer SHALL show their number as a badge. Rows SHALL show a hover state. With no clubs the section SHALL NOT show.

#### Scenario: Opening a club
- **WHEN** the athlete clicks Bonneville Cycling in the panel
- **THEN** the Clubs tab shows that club's page

#### Scenario: Unread discussions
- **WHEN** three threads in Wasatch Trail Runners' Discussions moved since the athlete last opened them on this computer
- **THEN** its row shows 3, and the badge clears when they open Discussions

### Requirement: The desktop toolbar
Across the content's top the desktop shell SHALL show one toolbar: the sidebar button, Back and Forward, the shown page's title once its large title has scrolled away, a search field reading "Find athletes" with its shortcut, and Add activity as the foundation's split button. Return in the search field SHALL open Find athletes with that query on the tab shown, or search again where it is already open. Pages SHALL NOT draw a second bar of their own above their large title; their actions SHALL sit in the toolbar after the title.

#### Scenario: Scrolling an activity
- **WHEN** the athlete scrolls an activity's page until its title passes under the toolbar
- **THEN** the toolbar shows the activity's title

#### Scenario: Searching from Clubs
- **WHEN** the athlete, on Clubs, types "sam" in the toolbar's field and presses Return
- **THEN** Find athletes opens on Clubs showing results for "sam"

#### Scenario: Forward
- **WHEN** the athlete goes back from an activity to the feed
- **THEN** Forward is enabled and returns to the activity
