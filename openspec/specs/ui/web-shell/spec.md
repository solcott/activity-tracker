# ui/web-shell Specification

## Purpose
How the web app frames its signed-in pages as a website rather than an app: a pinned header with links and actions, each page's heading in a sky that scrolls away under it, and a site footer. Web only; Android, desktop and iOS keep their own shells.

## Requirements

### Requirement: The web frames signed-in pages as a website
Signed in on the web, the screens that show navigation SHALL be framed by a website header pinned to the top of the window, at every width, in place of the sidebar, rail or bottom bar. Android and desktop SHALL keep their own shells. Full-screen flows SHALL show no header.

#### Scenario: Wide web window
- **WHEN** alice opens the feed on the web in a 1440dp-wide window
- **THEN** a violet header across the top shows the mark and "Activity Tracker", Feed, Search and Clubs with Feed underlined, an Add activity button and the You button, and there is no sidebar

#### Scenario: Desktop keeps its sidebar
- **WHEN** alice opens the feed in a 1440dp-wide desktop window
- **THEN** the sidebar shows and there is no website header

#### Scenario: Narrow web window
- **WHEN** alice opens Search on the web in a 390dp-wide window
- **THEN** the header shows the mark, a round Add button and a Menu button, and Menu lists Feed, Search, Clubs and You with Search checked

### Requirement: The header's actions
The header's mark SHALL open the feed. Each destination link SHALL open its tab at its root. Add activity SHALL offer a manual activity and a file import. You SHALL open the athlete's profile and show as selected while it is shown. The feed SHALL not show an Add button of its own while the header has one.

#### Scenario: Add from any page
- **WHEN** alice, on Search, chooses Add activity then Add manual activity
- **THEN** the manual activity form opens

#### Scenario: Link opens a tab
- **WHEN** alice, three pages deep in Clubs, chooses Feed in the header
- **THEN** the feed shows at its root

### Requirement: A page's heading sits in the sky
On the web, a page's top bar SHALL be drawn as its heading in the header's colour, under the header. The heading holds its back button when it has one, its title (a picker when it has a title menu) and subtitle, and its actions at the end. It sits over two layered mountain ranges whose peaks are rounded, ending on a strip of the page's background. The default ranges SHALL keep their slopes at any width, showing fewer peaks in a narrower window. Ranges drawn from the athlete's weeks follow "The feed's and own profile's ranges are the athlete's weeks" instead.

#### Scenario: Feed heading
- **WHEN** alice opens the feed on the web
- **THEN** "Following" with its scope menu and the refresh action sit in the violet under the header, over the two ranges

#### Scenario: Narrow ranges
- **WHEN** the window is 390dp wide on a page with the default ranges
- **THEN** the ranges show fewer peaks at the same slopes as in a wide window, not the wide window's peaks squeezed together

### Requirement: The feed's and own profile's ranges are the athlete's weeks
On the web feed and on the signed-in athlete's own profile, the near range SHALL have one peak per day of this week (Monday first) and the far range one per day of last week, from the athlete's week (`goals/athlete-week`). The ranges SHALL follow these rules:
- **Height:** each peak's height is the day's moving time, measured against the busiest day of either week, and never against less than one hour.
- **Valleys:** a day with nothing, or a day still to come, is flat ground.
- **Width:** from 600dp, the seven peaks span the content's width, lined up with the cards, and low default foothills carry the ranges to the window's edges. Under 600dp, the peaks span the window's width.
- **Default ranges:** every other page, another athlete's profile, a signed-out page, and an athlete with no activities in either week keep the default ranges.

#### Scenario: Friday's ride
- **WHEN** alice's week so far is 45 min Monday, 72 min Tuesday, nothing Wednesday, 50 min Thursday and a 95-minute ride today, Friday
- **THEN** the near range's Friday peak is its tallest, Wednesday, Saturday and Sunday are flat, and last week's peaks rise behind

#### Scenario: Another athlete's profile
- **WHEN** alice opens bob's profile on the web
- **THEN** its sky shows the default ranges

#### Scenario: No activities yet
- **WHEN** a new athlete with no activities opens the feed
- **THEN** the sky shows the default ranges

#### Scenario: A short week
- **WHEN** an athlete's busiest day across both weeks is 20 minutes
- **THEN** that day's peak rises to a third of the tallest a peak can be

### Requirement: A peak says its day
Pointing at a day's peak, or focusing it, SHALL show a label over the peak with the day and its moving time ("Fri · 1 h 35 m") and a dot on its summit, for this week's days up to today. The ranges SHALL take keyboard focus as one stop, with the arrow keys moving between days. Leaving or blurring SHALL hide the label. A day still to come SHALL show no label.

#### Scenario: Keyboard
- **WHEN** alice tabs to the ranges and presses the left arrow twice from Friday
- **THEN** the label moves to Wednesday and reads "Wed · 0 m"

### Requirement: The ranges describe the week to screen readers
Ranges drawn from the athlete's weeks SHALL be described to screen readers as this week's and last week's activity counts and moving time ("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h"). Nothing SHALL show on screen for it. Default ranges SHALL stay decorative.

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the feed's sky
- **THEN** it reads the heading, then the week's description

### Requirement: The ranges grow in once
Ranges drawn from the athlete's weeks SHALL rise from the ground over 600 ms, easing out, the first time a page shows them in a visit, and SHALL then stay still. A later change to the week SHALL ease to the new heights without rising from the ground. With reduced motion on, they SHALL appear at their heights.

#### Scenario: Reduced motion
- **WHEN** alice has reduced motion on and opens the feed
- **THEN** the ranges show at their heights with no movement

### Requirement: The sky scrolls away under the header
As a page scrolls, its heading and ranges SHALL move up with the content, unsquashed, under the header, and come back when it is scrolled to the top. Once most of the sky has gone the header SHALL show the page's title (with its title menu) after a divider, fading in, and once all of it has gone the header SHALL cast a shadow on the content under it.

#### Scenario: Scrolled Settings
- **WHEN** alice scrolls Settings on the web in a 760dp-wide window until its heading has gone
- **THEN** the header shows "Settings" after a divider beside Clubs, with a shadow under the header

#### Scenario: Back to the top
- **WHEN** alice scrolls Settings back to the top
- **THEN** the heading and ranges show again and the header's title and shadow go

### Requirement: Pages end with the site footer
On the web, every framed page SHALL end with the site footer across the window: the ranges rising into a dusk band holding the app's name and what it is, then Explore (Feed, Search, Clubs), You (Profile, Settings, Export your data) and About. This SHALL hold for lists, scrolling columns, the activity page and other custom layouts, and loading, failure and empty states. A full-window map SHALL show no footer. The footer's links SHALL open those places, and Export your data SHALL open the Account page.

#### Scenario: End of Settings
- **WHEN** alice scrolls to the end of Settings on the web
- **THEN** the footer follows Muted accounts across the whole window, with the Explore, You and About links

#### Scenario: Footer link
- **WHEN** alice chooses Export your data in the footer
- **THEN** the Account page opens over Settings in the You tab

#### Scenario: Activity page
- **WHEN** alice scrolls to the end of an activity's page on a wide window
- **THEN** the footer runs full width under both the cards and the side pane

#### Scenario: Map browse
- **WHEN** alice opens dive site browse on the web
- **THEN** no footer shows under the map

### Requirement: The footer reaches the window's foot
When a page's content is shorter than the window, the footer SHALL sit at the window's bottom edge, with the page's background filling the space between the content and the footer.

#### Scenario: One blocked account
- **WHEN** alice opens Blocked accounts with one row in a tall window
- **THEN** the footer sits at the bottom of the window, not straight under the row

### Requirement: Loading, failed and empty pages keep the footer
While a framed page is loading, has failed to load, or is empty, its state SHALL show under the sky with the footer at the window's foot.

#### Scenario: Feed with the server down
- **WHEN** the feed fails to load on the web
- **THEN** "Couldn't load your feed" with Try again shows, and the footer sits at the window's foot

### Requirement: The footer's About column
The footer SHALL have an About column after You. It holds Privacy, which opens the AppView's privacy page in a new tab, and "Signed in as @handle", whose handle opens the athlete's profile. Debug builds SHALL also show Source code, which opens the repository in a new tab, and release builds SHALL leave it out. Under 600dp, About SHALL be one muted line under Explore and You ("Privacy · @alice.test"), its parts still links.

#### Scenario: Release build
- **WHEN** alice uses a release web build
- **THEN** About shows Privacy and "Signed in as @alice.test", with no Source code

#### Scenario: Narrow window
- **WHEN** the window is 390dp wide
- **THEN** Explore and You stack, and About is one muted line under them

### Requirement: Panes beside each other keep plain bars
While Settings shows its list beside a page, both panes SHALL keep plain bars under the website header, with no sky.

#### Scenario: Wide Settings
- **WHEN** alice opens Settings on the web in a 1440dp-wide window
- **THEN** the header shows, and Settings' list and Activity defaults show side by side under plain bars

### Requirement: The web frames signing in as a website
Signed out on the web, sign-in SHALL be the site's front page, framed like a signed-in page: the website header pinned to the top, a heading in the sky over the ranges, and the site footer. Android, desktop and iOS SHALL keep their own sign-in screens. The header SHALL show the mark and "Activity Tracker", Sign in, and Create an account as its one filled action, and SHALL show no Feed, Search or Clubs. The mark SHALL open the front page.

#### Scenario: Wide window signed out
- **WHEN** someone opens the web app signed out in a 1440dp-wide window
- **THEN** a violet header shows the mark and "Activity Tracker", Sign in and a white Create an account button, with no Feed, Search or Clubs, and the site footer ends the page

#### Scenario: Narrow window signed out
- **WHEN** someone opens the web app signed out in a 390dp-wide window
- **THEN** the header shows the mark and a Sign in button, and Create an account shows on the page under Sign in

#### Scenario: Desktop keeps its sign-in
- **WHEN** someone opens the desktop app signed out
- **THEN** the sign-in screen shows with no website header or footer

### Requirement: The front page says what the app is
The web's front page SHALL head its sky with sign-in's headline and one line saying that the athlete's activities live in their own ATProto account and that they choose who sees each part. Under the sky it SHALL show sign-in's three promises and the sign-in form: the handle field, Sign in, and Create an account. From 840dp wide the promises SHALL sit beside the form; narrower, the promises SHALL sit above it. The sky's ranges SHALL be the still default ranges, drawing no one's data.

#### Scenario: Front page
- **WHEN** someone opens the web app signed out with no notice to show
- **THEN** the sky reads "Track every sport. Keep your data." with its line, and the three promises sit beside the handle field, Sign in and Create an account

#### Scenario: Ranges signed out
- **WHEN** someone points at the ranges on the front page
- **THEN** no label shows and the ranges stay still

### Requirement: The header's Sign in goes to the field
The signed-out header's Sign in SHALL move keyboard focus to the handle field and bring it into view. Create an account SHALL start creating an account as sign-in's own Create an account does.

#### Scenario: Sign in from the header
- **WHEN** someone scrolled to the footer chooses Sign in in the header
- **THEN** the page scrolls to the handle field and the field has focus

### Requirement: The front page's footer
Signed out, the site footer SHALL hold the app's name and what it is, and About, and SHALL show no Explore or You and no handle.

#### Scenario: Footer signed out
- **WHEN** someone scrolls to the end of the front page
- **THEN** the footer shows the app's name and About, with no Explore, You or "Signed in as"
