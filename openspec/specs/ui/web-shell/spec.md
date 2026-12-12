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
On the web a page's top bar SHALL be drawn as its heading in the header's colour, under the header: its back button when it has one, its title (a picker when it has a title menu) and subtitle, and its actions at the end, over two layered mountain ranges whose peaks are rounded, ending on a strip of the page's background. The ranges SHALL keep their slopes at any width, showing fewer peaks in a narrower window.

#### Scenario: Feed heading
- **WHEN** alice opens the feed on the web
- **THEN** "Following" with its scope menu and the refresh action sit in the violet under the header, over the two ranges

#### Scenario: Narrow ranges
- **WHEN** the window is 390dp wide
- **THEN** the ranges show fewer peaks at the same slopes as in a wide window, not the wide window's peaks squeezed together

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
