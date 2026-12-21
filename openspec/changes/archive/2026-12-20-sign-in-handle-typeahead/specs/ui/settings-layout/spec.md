## MODIFIED Requirements

### Requirement: Settings is a grouped list
Settings SHALL open with a search field (`ui/settings-search`) over a list of titled sections, in order: Account (one card showing the athlete's avatar, display name and handle, opening the Account page), General (units), Privacy & sharing (Activity defaults, Privacy zones, Show to people who aren't signed in, Search Bluesky when signing in, Segments & groups), Training (Training zones, Gear), Safety (Blocked accounts, Muted accounts), then Moderation where offered.

#### Scenario: Sections in order
- **WHEN** an athlete who isn't a moderator opens Settings
- **THEN** it shows the search field, then Account, General, Privacy & sharing, Training and Safety in that order, with no Moderation row and no Sign out row

#### Scenario: Moderator on desktop
- **WHEN** a moderator opens Settings on desktop or web
- **THEN** a Moderation row shows after Safety, last in the list

#### Scenario: Account row
- **WHEN** alice, signed in as `alice.test` with the display name Alice Rivera, opens Settings
- **THEN** the first section is Account, with one card showing her avatar, "Alice Rivera" and `alice.test` that opens the Account page

#### Scenario: Signed-out switch
- **WHEN** alice opens Settings
- **THEN** Privacy & sharing shows the "Show to people who aren't signed in" switch after Privacy zones

## ADDED Requirements

### Requirement: Bluesky search at sign-in is a device switch in Settings
Privacy & sharing SHALL show a "Search Bluesky when signing in" switch after "Show to people who aren't signed in", with one line saying it applies to this device and sends what's typed at sign-in to Bluesky's public search. It SHALL show and change the same device choice the login screen's offer sets (`auth/handle-typeahead`), take effect at once without saving, and be found by the settings search. On iOS it SHALL be the system's toggle in the native list.

#### Scenario: Turned on at sign-in
- **WHEN** alice turned Bluesky search on at sign-in and opens Settings
- **THEN** the "Search Bluesky when signing in" switch is on

#### Scenario: Turning it off
- **WHEN** alice turns the switch off and later signs out
- **THEN** the login screen sends nothing to Bluesky and offers the search again

#### Scenario: Another account on the device
- **WHEN** alice turned it on and bob then signs in on the same phone
- **THEN** bob's Settings show the switch on, since it belongs to the device
