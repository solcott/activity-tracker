# Spec Delta

## ADDED Requirements

### Requirement: Desktop navigates from an inset dusk panel
On desktop the shell SHALL show a dusk sidebar panel, rounded and inset 10dp from the window's edges: Feed, Search, Clubs and You in 32dp rows with the selected one a violet pill, then a Your clubs section listing the athlete's clubs with their logos and names, each opening the club's page on the Clubs tab. A club whose discussions have threads that moved since the athlete last opened its Discussions on this computer SHALL show their number as a badge. Rows SHALL show a hover state. With no clubs the section SHALL NOT show.

#### Scenario: Opening a club
- **WHEN** the athlete clicks Bonneville Cycling in the panel
- **THEN** the Clubs tab shows that club's page

#### Scenario: Unread discussions
- **WHEN** three threads in Wasatch Trail Runners' Discussions moved since the athlete last opened them on this computer
- **THEN** its row shows 3, and the badge clears when they open Discussions

### Requirement: Narrow windows collapse the panel to icons
Under 840dp wide the panel SHALL collapse to a 64dp column of icons, the destinations then the clubs' logos, each with a tooltip naming it and, for clubs, an unread dot for a non-zero count. Hiding the sidebar SHALL remove the panel at any width, and showing it SHALL bring back the form its width calls for.

#### Scenario: A 760dp window
- **WHEN** the athlete narrows the window to 760dp
- **THEN** the panel shows icons only, and hovering the second club's logo shows "Bonneville Cycling"

### Requirement: The desktop toolbar
Across the content's top the desktop shell SHALL show one toolbar: the sidebar button, Back and Forward, the shown page's title once its large title has scrolled away, a search field reading "Search athletes, clubs, segments" with its shortcut, and Add activity as the foundation's split button. Return in the search field SHALL open the Search tab with that query. Pages SHALL NOT draw a second bar of their own above their large title; their actions SHALL sit in the toolbar after the title.

#### Scenario: Scrolling an activity
- **WHEN** the athlete scrolls an activity's page until its title passes under the toolbar
- **THEN** the toolbar shows the activity's title

#### Scenario: Searching from Clubs
- **WHEN** the athlete, on Clubs, types "wasatch" in the toolbar's field and presses Return
- **THEN** the Search tab shows results for "wasatch"

#### Scenario: Forward
- **WHEN** the athlete goes back from an activity to the feed
- **THEN** Forward is enabled and returns to the activity
