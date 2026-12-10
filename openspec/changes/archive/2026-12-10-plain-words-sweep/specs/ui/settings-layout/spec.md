## MODIFIED Requirements

### Requirement: Segments & groups is native on iOS
On iOS the Segments & groups page SHALL be drawn with the system's own grouped list, switches, disclosure group and navigation bar, with each switch's explanation in one line, one More for the Segments section at its foot, and grouping as a strip opening to its described choices, and SHALL offer each choice under the same conditions the shared page does, with the same notes, in the same words.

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

#### Scenario: One More for the Segments section
- **WHEN** alice, with segment matching on, reads the Segments section
- **THEN** each switch has its one line and the section shows one More at its foot, which opens every switch's full text under its own line

### Requirement: The Account page is native on iOS
On iOS the Account page SHALL be drawn with the system's own grouped list, alerts and navigation bar. It SHALL show what the shared page shows, in the same words: the account, its server and its folded Technical details, the sign-in's status, where the account is managed, the data export, Sign out and Leave Activity Tracker. Ending the session with work pending SHALL ask first in a system alert.

#### Scenario: Copying the DID
- **WHEN** alice opens Technical details and taps Copy beside her Account ID (DID)
- **THEN** the DID is on the clipboard and the button reads "Account ID copied"

#### Scenario: An outdated sign-in
- **WHEN** alice signed in before the app asked for gear and leaving
- **THEN** the Sign-in section reads "You signed in before Activity Tracker asked for everything it now needs. Sign in again to use:", lists "Private gear, gear defaults and collections" and "Leaving Activity Tracker" in that order, and offers Sign in again

#### Scenario: Signing out with changes pending
- **WHEN** alice taps Sign out with 2 changes not uploaded
- **THEN** an alert titled "Sign out?" says the 2 changes stay on this device, with "Sign out anyway" as a destructive action and Cancel

#### Scenario: An export downloading files
- **WHEN** alice's export has fetched 3 of 10 files
- **THEN** the Your data section shows progress reading "Downloading files: 3 of 10" and Cancel export

#### Scenario: The session ending
- **WHEN** alice has confirmed signing out and the session is ending
- **THEN** Sign out, Sign in again and Leave Activity Tracker can't be tapped

### Requirement: Ignored devices is native on iOS
On iOS the Ignored devices page SHALL be drawn with the system's own list and navigation bar, and SHALL show what the shared page shows, in the same words: each ignored device by its maker and model, with the end of its serial or that it may match other units, and Stop ignoring; a failed Stop ignoring above the devices; and the empty page's explanation. Its loading SHALL follow `ui/content-loading`.

#### Scenario: Two ignored devices
- **WHEN** alice has ignored a Garmin Edge 840 whose serial ends 2071 and a Polar H10 known only by its model
- **THEN** the page lists "Garmin Edge 840" with "Serial …2071" and "Polar H10" with "Known only by its model, so it may match other units", each with Stop ignoring

#### Scenario: Un-ignore read aloud
- **WHEN** VoiceOver reads the Edge's Stop ignoring
- **THEN** it reads "Stop ignoring Garmin Edge 840"

#### Scenario: Nothing ignored
- **WHEN** alice has ignored no device
- **THEN** the page reads "No ignored devices. Devices you mark as not gear when importing are listed here."

#### Scenario: A failed un-ignore
- **WHEN** Stop ignoring fails because the server can't be reached
- **THEN** the failure shows above the devices and the devices stay

### Requirement: Segments & groups explains each choice in a line
Each switch on Segments & groups SHALL say what it does in one line. The Segments card SHALL show one More at its foot, opening each of its switches' full explanation in place under its line. Grouping SHALL be a strip summarising the current choice that opens to Off, People I follow and Anyone, each with a line saying what it means.

#### Scenario: Reading what matching shares
- **WHEN** alice taps the Segments card's More
- **THEN** the full explanation of what is shared and what turning it off deletes opens under its line, and each other switch's under its own
