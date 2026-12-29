# Spec Delta

## MODIFIED Requirements

### Requirement: The page pane heads itself
On a wide window on the web, Android and desktop, the page beside Settings' list SHALL head its pane with a small header: its title, on Android and desktop a back arrow when it is deeper than the pane's first page, and its actions. The list SHALL have no header of its own, because the heading over both panes says Settings.

#### Scenario: A sport's zones
- **WHEN** a wide window on Android or desktop shows a sport's zones, opened from Training zones, in the page pane
- **THEN** the pane's header shows a back arrow and the sport's zones title, and the list shows no header

#### Scenario: A sport's zones on the web
- **WHEN** a wide browser window shows a sport's zones in the page pane
- **THEN** the pane's header shows the title with no back arrow, and the browser's Back returns to Training zones

#### Scenario: First page
- **WHEN** a wide window shows Activity defaults in the page pane
- **THEN** its header shows the title with no back arrow
