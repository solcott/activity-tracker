# ui/ios-native-shell Specification

## MODIFIED Requirements

### Requirement: The system's tabs and stacks hold the screens
On iOS the signed-in app SHALL show its tabs, Feed, Explore, Clubs and You, with the system's tab control. You SHALL show the athlete's avatar (`ui/app-shell`). The app SHALL open and close screens with the system's navigation transitions. A screen closed by the app itself, such as after a save, SHALL leave the same way a screen closed by the athlete does. The tab bar SHALL NOT minimize on scroll, and nothing SHALL draw behind the tab bar or the navigation bars but Explore's map and sheet (`places/explore`).

#### Scenario: Opening an activity
- **WHEN** an athlete taps an activity in the feed
- **THEN** its page slides in over the feed with the system's push transition

#### Scenario: Closed by a save
- **WHEN** an athlete saves an edit to an activity
- **THEN** the edit screen leaves with the system's pop transition and the activity's page shows

#### Scenario: Search tab
- **WHEN** the app runs on an iPhone with iOS 26
- **THEN** Feed, Explore, Clubs and You share the tab bar, with no Search button beside it

#### Scenario: Scrolling the feed
- **WHEN** the athlete scrolls the feed down on iOS 26
- **THEN** the tab bar stays its full size

#### Scenario: iPad
- **WHEN** the app runs on an iPad
- **THEN** the tabs show as a sidebar the athlete can collapse to a tab bar at the top
