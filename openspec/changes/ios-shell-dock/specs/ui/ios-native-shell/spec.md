# Spec Delta

## MODIFIED Requirements

### Requirement: The system's tabs and stacks hold the screens
On iOS the signed-in app SHALL show its tabs, Feed, Clubs and You, with the system's tab control, and Search as the system's search tab, drawn apart from the others where the system places it. You SHALL show the athlete's avatar (`ui/app-shell`). The app SHALL open and close screens with the system's navigation transitions. A screen closed by the app itself, such as after a save, SHALL leave the same way a screen closed by the athlete does. The tab bar SHALL NOT minimize on scroll, and nothing SHALL draw behind the tab bar or the navigation bars.

#### Scenario: Opening an activity
- **WHEN** an athlete taps an activity in the feed
- **THEN** its page slides in over the feed with the system's push transition

#### Scenario: Closed by a save
- **WHEN** an athlete saves an edit to an activity
- **THEN** the edit screen leaves with the system's pop transition and the activity's page shows

#### Scenario: Search tab
- **WHEN** the app runs on an iPhone with iOS 26
- **THEN** Feed, Clubs and You share the tab bar and Search is a round button beside it

#### Scenario: Scrolling the feed
- **WHEN** the athlete scrolls the feed down on iOS 26
- **THEN** the tab bar stays its full size

#### Scenario: iPad
- **WHEN** the app runs on an iPad
- **THEN** the tabs show as a sidebar the athlete can collapse to a tab bar at the top

## ADDED Requirements

### Requirement: The iPad sidebar
On iPad the tabs SHALL be sidebar-adaptable: the sidebar SHALL open with an Add activity row opening Add's choices as the system menu, then Feed, Search, Clubs and You, then a Your clubs section listing the athlete's clubs with their logos and names, each opening the club's page on the Clubs tab. A club whose discussions have threads that moved since the athlete last opened its Discussions on this device SHALL show their number as the row's badge. Collapsing the sidebar SHALL show the tabs at the top as the system does.

#### Scenario: Opening a club from the sidebar
- **WHEN** the athlete taps Wasatch Trail Runners under Your clubs
- **THEN** the Clubs tab shows that club's page

#### Scenario: Unread discussions
- **WHEN** two threads in Salt Lake Divers' Discussions got replies since the athlete last opened them on this iPad
- **THEN** its sidebar row shows a badge of 2, and it clears when they open Discussions

#### Scenario: No clubs
- **WHEN** the athlete belongs to no club
- **THEN** the sidebar shows no Your clubs section

### Requirement: Settings beside the iPad sidebar
Settings' split SHALL follow the width its column gets beside the sidebar (`ui/settings-layout`): list and page side by side when the column has room, one column whose pages push when it hasn't.

#### Scenario: A 13-inch iPad in landscape
- **WHEN** the athlete opens Settings with the sidebar shown
- **THEN** the sidebar, Settings' list and the open page show as three columns

#### Scenario: An 11-inch iPad upright
- **WHEN** the athlete opens Settings on an 11-inch iPad held upright
- **THEN** the system shows the top tab bar in place of the sidebar, so Settings' column is the screen's width (834 points, past `settingsSplitFits`' 700) and Settings shows its list and the open page side by side

#### Scenario: A column too narrow for two panes
- **WHEN** Settings' column is narrower than 700 points (Slide Over, or a narrow Split View)
- **THEN** Settings is one column and tapping Activity defaults pushes its page
