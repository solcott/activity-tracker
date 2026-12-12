# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
