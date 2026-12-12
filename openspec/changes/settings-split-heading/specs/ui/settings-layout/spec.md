# Spec Delta

## ADDED Requirements

### Requirement: The page pane heads itself
On a wide window on the web, Android and desktop, the page beside Settings' list SHALL head its pane with a small header: its title, a back arrow when it is deeper than the pane's first page, and its actions. The list SHALL have no header of its own, because the heading over both panes says Settings.

#### Scenario: A sport's zones
- **WHEN** a wide window shows a sport's zones, opened from Training zones, in the page pane
- **THEN** the pane's header shows a back arrow and the sport's zones title, and the list shows no header

#### Scenario: First page
- **WHEN** a wide window shows Activity defaults in the page pane
- **THEN** its header shows the title with no back arrow

### Requirement: One bar over the split on Android tablets and desktop
On an Android tablet, one top bar SHALL span both panes, reading "Settings" with back. On desktop, the shell's toolbar SHALL read "Settings" while the split shows, with no large title over the panes. Neither pane SHALL draw a full bar.

#### Scenario: Android tablet
- **WHEN** an athlete opens Settings on an Android tablet in landscape
- **THEN** one bar reads "Settings" over both panes, and the page pane has its small header

#### Scenario: Desktop
- **WHEN** an athlete opens Settings in a wide desktop window
- **THEN** the toolbar reads "Settings", and the panes sit under it with only the page's small header
