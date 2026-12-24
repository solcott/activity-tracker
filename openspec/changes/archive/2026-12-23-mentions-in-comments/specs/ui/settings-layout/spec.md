# Spec Delta

## MODIFIED Requirements

### Requirement: Settings is a grouped list
Settings SHALL open with a search field (`ui/settings-search`) over a list of titled sections, in order: Account (one card showing the athlete's avatar, display name and handle, opening the Account page), General (units), Privacy & sharing (Activity defaults, Privacy zones, Show to people who aren't signed in, Who can mention you, Search Bluesky when signing in, Segments & groups), Training (Training zones, Gear), Safety (Blocked accounts, Muted accounts), then Moderation where offered.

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

#### Scenario: Who can mention you
- **WHEN** alice opens Settings
- **THEN** Privacy & sharing shows "Who can mention you" with her current choice, right after "Show to people who aren't signed in"
