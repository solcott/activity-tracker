# Spec Delta

## MODIFIED Requirements

### Requirement: Settings is a grouped list
Settings SHALL open with a search field (`ui/settings-search`) over a list of titled sections, in order: Account (one card showing the athlete's avatar, display name and handle, opening the Account page), General (units), Privacy & sharing (Activity defaults, Privacy zones, Segments & groups), Training (Training zones, Gear), Safety (Blocked accounts, Muted accounts), then Moderation where offered. Sign out SHALL NOT be on the list; it is on the Account page. Each row that opens a page SHALL be drawn as a navigation row, not a button.

#### Scenario: Sections in order
- **WHEN** an athlete who isn't a moderator opens Settings
- **THEN** it shows the search field, then Account, General, Privacy & sharing, Training and Safety in that order, with no Moderation row and no Sign out row

#### Scenario: Moderator on desktop
- **WHEN** a moderator opens Settings on desktop or web
- **THEN** a Moderation row shows after Safety, last in the list

#### Scenario: Account row
- **WHEN** alice, signed in as `alice.test` with the display name Alice Rivera, opens Settings
- **THEN** the first section is Account, with one card showing her avatar, "Alice Rivera" and `alice.test` that opens the Account page

### Requirement: The Settings list is native on iOS
On iOS the Settings list SHALL be drawn with the system's own grouped list, navigation bar, search field and controls, and SHALL offer what the shared list offers: the search, the sections in the same order, the units choice saved in place, and a row per page with its summary. For the same state it SHALL say what the shared list says, in the same words. It SHALL NOT offer Moderation, on an iPhone or an iPad.

#### Scenario: Summaries
- **WHEN** alice, with one privacy zone, hidden route ends, Followers as her default visibility and segment matching on, opens Settings on an iPhone
- **THEN** the rows read "Followers", "1 zone, start and end hidden" and "Matching on", as the shared list does

#### Scenario: A summary not read yet
- **WHEN** the privacy zones haven't been read
- **THEN** the Privacy zones row shows its title and no summary

#### Scenario: Switching units
- **WHEN** an athlete chooses Imperial under General
- **THEN** the choice can't be changed again while it saves, the line under it reads "Saving…", and then "Miles, feet, °F"

#### Scenario: A moderator on an iPad
- **WHEN** a moderator opens Settings on an iPad
- **THEN** the list ends with Safety and shows no Moderation row

#### Scenario: Searching on iOS
- **WHEN** alice types "heart" in the native search field
- **THEN** the native list shows the same matches, grouped by page, as the shared list does

### Requirement: Activity defaults is native on iOS
On iOS the Activity defaults page SHALL be drawn with the system's own grouped list, disclosure groups and navigation bar as a card of strips, and SHALL offer what the shared page offers: who new activities are shown to, each detail category's default as a strip that opens to its described choices, the Followers note, and the note under the choices, folded to one line with More. For the same state it SHALL say what the shared page says, in the same words.

#### Scenario: A category capped by the activity
- **WHEN** alice's defaults are Followers for new activities and she opens a detail category's strip
- **THEN** it offers Followers, Mutuals and Only me, and shows Public unavailable

#### Scenario: Followers without approval
- **WHEN** alice, who doesn't approve followers, has Followers as a default
- **THEN** the page reads, in one line with More, that anyone who follows her can see what she shares with Followers, and More adds "Turn on Approve followers in your profile to choose who."

#### Scenario: A session that can't choose
- **WHEN** alice's session was signed in before it could reach her spaces
- **THEN** every strip is dimmed, summarises Public, and the note reads "Sign in again to choose who sees your activities. Until then they're Public."

#### Scenario: Saving
- **WHEN** alice changes a default
- **THEN** the choices can't be changed while it saves, the note reads "Saving…", and then the help again

#### Scenario: A failed save
- **WHEN** saving a default fails
- **THEN** the page shows the shared failure text under the note

### Requirement: Segments & groups is native on iOS
On iOS the Segments & groups page SHALL be drawn with the system's own grouped list, switches, disclosure group and navigation bar, with each switch's explanation in one line with More and grouping as a strip opening to its described choices, and SHALL offer each choice under the same conditions the shared page does, with the same notes, in the same words.

#### Scenario: Leaderboards follow matching
- **WHEN** alice turns segment matching off
- **THEN** the leaderboard and bracket-board switches are no longer shown

#### Scenario: A grouping choice never made
- **WHEN** alice has never been asked whether to group her activities
- **THEN** the grouping strip summarises Off

#### Scenario: A session that can't use them
- **WHEN** alice's session was signed in before it could use segments and grouping
- **THEN** both choices are dimmed and their notes read "Sign in again to use segments." and "Sign in again to use group activities."

#### Scenario: Saving a switch
- **WHEN** alice turns on the bracket boards
- **THEN** the segment switches can't be changed while it saves and the segments note reads "Saving…"

### Requirement: Privacy zones is native on iOS
On iOS the Privacy zones page SHALL be drawn with the system's own grouped list, a native map and navigation bar, in the shared page's words: the map of the zones; each zone as a strip by its name with its radius in the athlete's units, opening to its radius choices and Remove; Hide start and end as a strip with Off; and the shared notes on what zones do, hiding an activity's start or end, and other apps' copies, each one line with More. The map SHALL show each zone's stored centre and radius only. Its loading SHALL follow `ui/content-loading`.

#### Scenario: A zone's radius
- **WHEN** alice, whose units are metric, chooses 600 m for Home
- **THEN** the change is saved, Home's strip reads "0.60 km", and its circle on the map grows

#### Scenario: Removing a zone
- **WHEN** alice removes Home, her only zone
- **THEN** Home is removed from the list and the map, and the page reads "No privacy zones yet."

#### Scenario: Hiding the ends
- **WHEN** alice chooses Off under Hide start and end
- **THEN** her routes' starts and ends are no longer hidden outside her zones

## ADDED Requirements

### Requirement: Activity defaults is a card of strips
The Activity defaults page SHALL show who sees new activities as a strip, then one strip per detail category, each summarising its current audience. A strip SHALL open to the four audiences as a list, each with a line saying who that is, those wider than the activity's shown unavailable. The page's notes SHALL be one line each with More.

#### Scenario: Opening Heart rate
- **WHEN** alice opens the Heart rate strip
- **THEN** it lists Public, Followers, Mutuals and Only me, each with who that is, with her current choice marked

### Requirement: Segments & groups explains each choice in a line
Each switch on Segments & groups SHALL say what it does in one line, with More opening its full explanation in place. Grouping SHALL be a strip summarising the current choice that opens to Off, People I follow and Anyone, each with a line saying what it means.

#### Scenario: Reading what matching shares
- **WHEN** alice taps More under Find segments on my activities
- **THEN** the full explanation of what is shared and what turning it off deletes opens under the line

### Requirement: Privacy zones shows a map
The Privacy zones page SHALL show a map of the athlete's zones, each drawn as a circle at its stored centre with its radius and labelled with its name, fitted to show every zone. The place the athlete chose SHALL NOT be shown, since it isn't kept. With no zones the map SHALL be left out. Previews and tests SHALL draw it without loading map tiles.

#### Scenario: Two zones
- **WHEN** alice, with Home at 400 m and Work at 250 m, opens Privacy zones
- **THEN** the map shows two labelled circles of those radii, fitted to both

#### Scenario: No zones
- **WHEN** an athlete with no zones opens Privacy zones
- **THEN** the page shows no map and says there are no privacy zones yet
