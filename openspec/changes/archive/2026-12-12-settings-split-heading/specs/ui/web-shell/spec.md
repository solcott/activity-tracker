# Spec Delta

## REMOVED Requirements

### Requirement: Panes beside each other keep plain bars
**Reason**: Settings' split now sits under one sky, with the page heading its own pane.
**Migration**: See "Settings' split sits under one sky" and the requirements after it.

## ADDED Requirements

### Requirement: Settings' split sits under one sky
On the web, while Settings shows its list beside a page, one heading SHALL sit in the sky across the page width: "Settings", with its back button when Settings has somewhere to go back to. Both panes SHALL sit under it, inside the header's width (1104dp with its margins), lined up with the header.

#### Scenario: Wide Settings
- **WHEN** alice opens Settings on the web in a 1440dp-wide window
- **THEN** "Settings" sits in the sky over both panes, and the list and Activity defaults sit under it within the header's width

### Requirement: The split's sky scrolls away with either pane
Scrolling either pane down SHALL first lift the sky away under the header, as any page's does, before the pane's own content moves. Once most of it has gone, the header SHALL show "Settings". Scrolling up SHALL bring the sky back only once both panes are at their tops.

#### Scenario: Scrolling the page
- **WHEN** alice scrolls Activity defaults down with Settings wide on the web
- **THEN** the sky goes first and the header shows "Settings", and then the page scrolls

#### Scenario: Back up with the list scrolled
- **WHEN** the list is scrolled down and alice scrolls the page back to its top
- **THEN** the sky stays away until the list is at its top too

### Requirement: The split ends with one footer
The site footer SHALL sit under both panes, full width. Scrolling past a pane's end SHALL reveal the footer only once both panes have reached their ends. A pane whose content fits its space counts as at its end.

#### Scenario: Short list, long page
- **WHEN** the list fits its pane and alice scrolls Training zones down to its end and keeps scrolling
- **THEN** the footer rises into view under both panes

#### Scenario: Page not at its end
- **WHEN** alice scrolls over the list while the page isn't at its end
- **THEN** the footer stays out of view
