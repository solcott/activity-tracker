# ui/ios-native-shell Specification

## Purpose
How the iOS app's navigation behaves now that the system's own tabs, stacks and transitions hold its screens, all drawn natively with no Compose UI in the app, and what its native sign-in screen shows.

## Requirements

### Requirement: The system's tabs and stacks hold the screens
On iOS the signed-in app SHALL show its tabs, Feed, Explore, Clubs and You, with the system's tab control. You SHALL show the athlete's avatar (`ui/app-shell`). The app SHALL open and close screens with the system's navigation transitions. A screen closed by the app itself, such as after a save, SHALL leave the same way a screen closed by the athlete does. The tab bar SHALL NOT minimize on scroll, and nothing SHALL draw behind the tab bar or the navigation bars but Explore's map and sheet (`places/explore`).

#### Scenario: Opening an activity
- **WHEN** an athlete taps an activity in the feed
- **THEN** its page slides in over the feed with the system's push transition

#### Scenario: Closed by a save
- **WHEN** an athlete saves an edit to an activity
- **THEN** the edit screen leaves with the system's pop transition and the activity's page shows

#### Scenario: Four tabs
- **WHEN** the app runs on an iPhone with iOS 26
- **THEN** Feed, Explore, Clubs and You share the tab bar, with no Search button beside it

#### Scenario: Scrolling the feed
- **WHEN** the athlete scrolls the feed down on iOS 26
- **THEN** the tab bar stays its full size

#### Scenario: iPad
- **WHEN** the app runs on an iPad
- **THEN** the tabs show as a sidebar the athlete can collapse to a tab bar at the top

### Requirement: Each tab keeps its place
Each tab SHALL keep its own stack of screens. Choosing another tab and coming back SHALL show the screen that was on top, and choosing the tab already shown SHALL return it to its first screen.

#### Scenario: Away and back
- **WHEN** an athlete opens an activity from the feed, chooses Explore, then chooses Feed
- **THEN** the activity's page shows, and back returns to the feed

#### Scenario: Choosing the current tab
- **WHEN** an athlete with a profile and an activity open on the You tab taps You again
- **THEN** the tab shows their own profile, with nothing left to go back to

### Requirement: A covered screen is as it was left
A screen that another screen covered, or whose tab the athlete left, SHALL show what it showed before when the athlete returns: the same content at the same scroll position, without loading again from empty.

#### Scenario: Back to the feed
- **WHEN** an athlete scrolls the feed, opens an activity and goes back
- **THEN** the feed shows the same activities at the same scroll position, with no first-load spinner

### Requirement: A sheet goes with its page
When another page takes the place of the page on screen, whether a link opened it or the athlete did, whatever sheet or question the first page had up SHALL close, as a swipe down closes it, so nothing is left over the new page. Record's sheet, which is part of its page, SHALL show only while Record is the page on screen, and SHALL be back when the athlete returns to it.

#### Scenario: A link over a report
- **WHEN** a link to a club's review opens while the report sheet is up over a thread
- **THEN** the sheet closes and the review shows

#### Scenario: A link while recording
- **WHEN** a link to a club opens while Record is on screen, and the athlete then goes back
- **THEN** the club shows with nothing over it, and Record is back with its sheet

### Requirement: Whole-window flows hide the tabs
The tabs SHALL NOT show over a flow that takes the whole window: recording, adding an activity by hand, importing, editing an activity, editing the profile, the media gallery, and the full-screen route and segment maps. They SHALL show again when the flow closes.

#### Scenario: Recording
- **WHEN** an athlete opens Record from the feed
- **THEN** the tabs are hidden, and they show again when Record closes

### Requirement: The app follows the session
The iOS app SHALL show the sign-in screen while signed out and the tabs, starting on Feed, once signed in. While a leave of the account is in progress it SHALL show only the leave, and after the athlete left on another device only the choice to discard or rejoin. Signing out SHALL forget every tab's stack.

#### Scenario: Signing in
- **WHEN** an athlete completes sign-in
- **THEN** the tabs show with the feed on top

#### Scenario: Signing out
- **WHEN** an athlete with screens open on two tabs signs out and signs in again
- **THEN** each tab shows its first screen

#### Scenario: Leaving
- **WHEN** an athlete starts leaving Activity Tracker
- **THEN** only the leave's progress shows, with no tabs

### Requirement: Requests from outside open their screen
A tap on the recording notification SHALL open Record, and a tap on the export-ready notification SHALL open Settings and its Account page, on the tab then shown. An unfinished recording of the signed-in account SHALL be offered when the app opens. A link the app is opened with, whether an `activitytracker` URL or a Universal Link, SHALL open its page on the tab it belongs to, with its parents under it (`ui/deep-links`).

#### Scenario: Recording notification
- **WHEN** an athlete on the Explore tab taps the recording notification
- **THEN** Record opens over the Explore tab

#### Scenario: Unfinished recording
- **WHEN** the app opens signed in with a recording of that account still going
- **THEN** Record opens over the feed

#### Scenario: Link to a settings page
- **WHEN** `activitytracker://settings/training-zones/history` is opened while the athlete is on the Explore tab
- **THEN** the You tab is chosen, and its stack shows the profile, Settings, Training zones and History, with the system's back button on History

#### Scenario: Link while the app is running
- **WHEN** a link to a segment is opened while the app shows an activity on the Feed tab
- **THEN** the segment's page opens over the activity on the Feed tab

### Requirement: The sign-in screen is native
On iOS the sign-in screen SHALL be drawn with the system's own controls and SHALL offer what the shared sign-in screen offers: the handle field, Sign in, progress while signing in, and Cancel while waiting for the browser. The handle field SHALL not capitalise or autocorrect, and its keyboard's action SHALL submit.

#### Scenario: Nothing typed
- **WHEN** the handle field is empty or only spaces
- **THEN** Sign in is disabled

#### Scenario: Submitting from the keyboard
- **WHEN** an athlete types `alice.test` and taps the keyboard's Go
- **THEN** sign-in starts, the field is disabled and progress shows in place of Sign in

#### Scenario: Waiting for the browser
- **WHEN** the system's sign-in sheet is open
- **THEN** the screen says to continue in the browser and offers Cancel, which returns it to the handle field

### Requirement: The native sign-in screen says what the shared one says
The native sign-in screen SHALL show the same promises, notices and messages, in the same words and the same places, as the shared sign-in screen for the same state: the promises, or the one notice for having left Activity Tracker, a chosen Sign in again, or an expired session with a recording still running behind it; a failed sign-in with its reason under the handle field; and Create an account.

#### Scenario: Server unreachable
- **WHEN** sign-in can't start because the server can't be reached
- **THEN** the screen shows "Couldn't start sign-in. Couldn't reach the server." under the handle field

#### Scenario: Expired session
- **WHEN** the last session ended because it expired
- **THEN** the screen shows the expired notice in place of the promises, and the handle is filled in

#### Scenario: After leaving
- **WHEN** `alice.test` has just left Activity Tracker
- **THEN** the screen shows the notice that she left and that her atproto account `alice.test` is unchanged, with the handle field empty

### Requirement: Every screen has a native view
Every screen the iOS app can show (each serializable screen of a screen contract) SHALL have a native view registered in the app's
screen registry, and `./gradlew check` SHALL fail naming any screen that has none.

#### Scenario: A new screen without its view
- **WHEN** a feature adds a screen to its contract and registers no native view for it
- **THEN** `./gradlew check` fails and names the screen

### Requirement: Swipe back works on every native screen
An athlete SHALL be able to go back by swiping from the screen's leading edge on every screen that has one to go back to. The swipe SHALL follow the finger and SHALL be cancellable.

#### Scenario: An activity's page
- **WHEN** an athlete swipes from the left edge of an activity's page
- **THEN** the page follows the finger, the feed shows beneath it, and letting go past half way returns to the feed

#### Scenario: Cancelled
- **WHEN** an athlete starts the swipe and lets go near the edge
- **THEN** the activity's page settles back and stays open

#### Scenario: A tab's first screen
- **WHEN** an athlete swipes from the left edge of the feed
- **THEN** nothing closes and the app keeps responding

#### Scenario: A map
- **WHEN** an athlete swipes from the left edge of the full-screen route map
- **THEN** the map screen goes back and the map itself doesn't pan

### Requirement: Every native screen turns with the device
The iOS app SHALL show upright and on either side on an iPhone, and any way up on an iPad, turning with the device on every screen. Turning SHALL keep each tab's stack, the screen on top and what it shows.

#### Scenario: An iPhone turned on the feed
- **WHEN** an athlete turns an iPhone showing the feed onto its side
- **THEN** the feed and the tabs lay out across the wider screen, at the same place in the feed

#### Scenario: An activity turned
- **WHEN** an athlete turns an iPhone showing an activity onto its side
- **THEN** the activity lays out across the wider screen, and back returns to the screen it was opened from

#### Scenario: An iPad upside down
- **WHEN** an athlete turns an iPad upside down
- **THEN** the app turns to stay upright for them

#### Scenario: An iPhone upside down
- **WHEN** an athlete turns an iPhone upside down
- **THEN** the app stays as it was

### Requirement: The iOS app draws nothing with Compose
The iOS app SHALL draw every screen, sheet and sub-screen natively, and SHALL ship none of Compose UI, Compose Foundation, Compose Material, Skia or a library that only draws Compose UI. The presenters SHALL still run on the Compose runtime. `./gradlew check` SHALL fail when the iOS app's Kotlin would resolve any of those UI libraries.

#### Scenario: A UI library reaches the iOS build
- **WHEN** a module the iOS app links adds a dependency that brings Compose UI with it
- **THEN** `./gradlew check` fails and names the library and the module path that brought it

#### Scenario: The release app
- **WHEN** the Release app is built for iOS
- **THEN** its binary holds no Skia or Compose UI symbols and its bundle no Compose resources

#### Scenario: Other platforms
- **WHEN** the Android, desktop or web app is built
- **THEN** it draws its screens with the shared Compose UI exactly as before

### Requirement: The iPad sidebar
On iPad the tabs SHALL be sidebar-adaptable: the sidebar SHALL open with an Add activity row opening Add's choices as the system menu, then Feed, Explore, Clubs and You, then a Your clubs section listing the athlete's clubs with their logos and names, each opening the club's page on the Clubs tab. A club whose discussions have threads that moved since the athlete last opened its Discussions on this device SHALL show their number as the row's badge. Collapsing the sidebar SHALL show the tabs at the top as the system does.

#### Scenario: Opening a club from the sidebar
- **WHEN** the athlete taps Wasatch Trail Runners under Your clubs
- **THEN** the Clubs tab shows that club's page

#### Scenario: Unread discussions
- **WHEN** two threads in Salt Lake Divers' Discussions got replies since the athlete last opened them on this iPad
- **THEN** its sidebar row shows a badge of 2, and it clears when they open Discussions

#### Scenario: No clubs
- **WHEN** the athlete belongs to no club
- **THEN** the sidebar shows no Your clubs section

### Requirement: Keyboard shortcuts on iPad
With a hardware keyboard the iOS app SHALL answer desktop's shortcuts for what it offers: ⌘N New activity, ⌘O Import a file, ⌘F Find athletes, ⌘1 to ⌘4 Feed, Explore, Clubs and You, each where it was left, and ⌘, Settings. Help SHALL open Settings' Help page. They SHALL be listed in the system's menu bar and shortcut list in desktop's words, and be off over a full-screen flow, such as adding an activity.

#### Scenario: Switching tabs
- **WHEN** the athlete presses ⌘2 with a place open on Explore
- **THEN** Explore shows with that place still open

#### Scenario: While adding an activity
- **WHEN** the athlete presses ⌘1 while Add activity is open
- **THEN** nothing happens, and what they entered stays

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
