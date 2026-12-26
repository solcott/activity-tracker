## MODIFIED Requirements

### Requirement: The shell's colours
The shells on Android, iOS and desktop SHALL draw from one palette, the same values as the web shell's: dusk (#2B2140) as the ground of navigation and of the Your week card, Ridgeline Violet (#5B3FC4) for the selected destination's pill and for Add, #9C86F0 for past days' bars and white for today. In dark mode the page SHALL be Night Ground (#141316), the Your week card and floating navigation dusk one step up (#2A2140) edged by a 1px #CABEFF hairline at 15%, attached navigation (Android's bar and rail) a deeper dusk (#1E1830), and past days' bars #8E78E0. Text and icons on dusk SHALL meet WCAG AA contrast.

#### Scenario: Dark mode card
- **WHEN** the athlete opens the feed on desktop in dark mode
- **THEN** the Your week card is dusk #2A2140 with a faint violet hairline on the near-black page, its past days' bars #8E78E0 and today white

#### Scenario: Same colours on every platform
- **WHEN** Android's bar, the iPhone's week pill and desktop's panel are shown in light mode
- **THEN** all three stand on the same dusk #2B2140

### Requirement: The Your week card heads the feed
The athlete's own feed SHALL open with the Your week card on desktop, drawn from the athlete's week (`goals/athlete-week`): "Your week" and the week's dates, this week's time, distance and number of activities in the athlete's units, then seven day bars Monday to Sunday with their initials, today's bar white and its initial bold. On a window under 600dp wide the figures SHALL sit above the bars; wider, the figures SHALL sit at the start and the bars beside them. The card SHALL scroll with the feed, and no other feed or tab SHALL show it. Android and iOS SHALL show the week in the feed's sky instead (`ui/phone-sky`).

#### Scenario: A phone's feed
- **WHEN** the athlete opens the feed on a phone
- **THEN** the feed's sky holds the week and no Your week card shows

#### Scenario: A narrow window
- **WHEN** the athlete with 6 h 12, 31.4 mi and 4 activities this week opens the feed in a 500dp-wide desktop window
- **THEN** the feed's first item is the Your week card reading "Your week", "Dec 8 – 14", 6 h 12, 31.4 mi and 4 over seven bars with today's white

#### Scenario: A wide window
- **WHEN** the athlete opens the feed in a 1200dp-wide desktop window
- **THEN** the card's figures sit at its start and the seven bars beside them on one row

#### Scenario: Another athlete's feed
- **WHEN** the athlete opens a club's feed or another athlete's profile
- **THEN** no Your week card shows

### Requirement: Android tablets navigate from a dusk rail
On Android in a window from 600dp wide, the shell SHALL show Material 3 Expressive's collapsed navigation rail, 96dp wide and the window's full height on dusk, with no shadow: Add as a 56dp violet button at its top opening Add's choices as the FAB menu beside it, then Feed, Explore, Clubs and You with their labels, the selected one a violet pill. In dark mode the rail SHALL be the deeper attached dusk. The rail SHALL carry no week; the feed's sky is the week. The rail SHALL sit inside the display cutout and the system bars.

#### Scenario: A tablet upright
- **WHEN** the athlete opens the feed on an 800dp-wide tablet
- **THEN** a 96dp dusk rail runs down the left edge with Add at its top and Feed selected, and the feed's sky spans the top beside it

#### Scenario: Add from the rail
- **WHEN** the athlete taps the rail's Add on a tablet that can record
- **THEN** Record, Manual activity and Import a file open beside it
