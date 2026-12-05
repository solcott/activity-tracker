# Spec Delta

## MODIFIED Requirements

### Requirement: Activity defaults page
An Activity defaults page SHALL hold the default activity visibility and each detail category's default, with the same choices, caps, locked note, saving and failure reporting that `feed/activity-visibility` and `feed/detail-visibility` require. A change SHALL show at once and be queued (`data/outbox`). A change that can't be queued SHALL be reported on that page; one the server refuses SHALL be listed in the upload queue as Activity defaults.

#### Scenario: Changing a category default
- **WHEN** an athlete opens Activity defaults and sets Heart rate to Only me
- **THEN** the default saves and the page shows Heart rate as Only me

#### Scenario: Changed offline
- **WHEN** an athlete sets Heart rate to Only me while offline
- **THEN** the page shows Heart rate as Only me at once, and the default is published once the device is back online

#### Scenario: Failed save
- **WHEN** a default can't be queued because the session can't reach the athlete's spaces
- **THEN** the Activity defaults page reports the failure and shows the earlier choice

#### Scenario: Refused save
- **WHEN** the server refuses a queued change to a default
- **THEN** the page keeps showing the new choice, and the upload queue lists the refused Activity defaults change to retry or discard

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
- **THEN** the strip shows the new choice at once and the choices stay available, and the note reads that the change is waiting to upload until it is sent, and then the help again

#### Scenario: A failed save
- **WHEN** a default can't be queued
- **THEN** the page shows the shared failure text under the note

### Requirement: The gear editor is native on iOS
On iOS the gear item form SHALL be drawn with the system's own grouped form and navigation bar, and SHALL offer the shared form's fields in its words and limits: the name, required; the type and, when it has kinds, the kind; brand and model; the weight in whole grams; the starting distance in the athlete's units and the starting time; and the notes. Save SHALL be in the bar. Its loading SHALL follow `ui/content-loading`.

#### Scenario: A new item
- **WHEN** alice opens Add gear from Gear
- **THEN** the form is titled "Add gear", its name is empty, and it starts at Only me

#### Scenario: Saving without a name
- **WHEN** alice taps Save with the name empty
- **THEN** nothing is saved, and the name field reads "Give your gear a name" in the error colour

#### Scenario: A kind on one line
- **WHEN** alice edits her gravel bike, a bike whose kind is Gravel
- **THEN** the Kind row shows "Gravel" at its trailing end on one line, and its menu offers None and each kind of bike

#### Scenario: Weight takes digits only
- **WHEN** alice types "9a" into an empty weight
- **THEN** the weight reads "9"

#### Scenario: A starting distance in miles
- **WHEN** alice's units are imperial
- **THEN** the starting distance is labelled "Starting distance (mi)"

#### Scenario: Saved offline
- **WHEN** alice saves her gravel bike while the server can't be reached
- **THEN** the form closes, Gear lists the bike with what she entered, and it is published once the server can be reached

#### Scenario: A failed save
- **WHEN** saving can't be queued because the session can't reach the space for the item's visibility
- **THEN** the failure shows at the top of the form and what alice entered stays

### Requirement: Saving the iOS zones forms
On iOS the default zones' form and a sport's zones form SHALL have Save in the bar, unavailable until the saved values have loaded, while saving, and while any field holds a value out of its range, which SHALL show in the error colour. A save SHALL be queued (`data/outbox`) and return to Training zones, which shows the new values at once. A save that can't be queued SHALL show at the top of the form and keep what was entered; one the server refuses SHALL be listed in the upload queue.

#### Scenario: A value out of range
- **WHEN** alice types 300 as her max heart rate
- **THEN** the field shows in the error colour and Save is unavailable

#### Scenario: Saved offline
- **WHEN** alice saves her default zones while the server can't be reached
- **THEN** the form returns to Training zones, which shows the new zones at once, and they are published once the server can be reached

#### Scenario: A failed save
- **WHEN** saving can't be queued because the session can't reach the athlete's spaces
- **THEN** the failure shows at the top of the form and what alice entered stays
