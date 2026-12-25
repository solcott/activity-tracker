# ui/app-shell Specification

## ADDED Requirements

### Requirement: You is marked while the Inbox holds something
While the Inbox entry's count (`graph/people-inbox`) is above zero, You SHALL carry a mark in every shell, whether or not You is selected. A screen reader SHALL read the count with You.

#### Scenario: A mention arrives
- **WHEN** alice is on the feed and has one new mention
- **THEN** You carries the mark, and a screen reader reads "You, 1 in Inbox"

#### Scenario: Read
- **WHEN** nothing waits and she opens the Inbox with that mention
- **THEN** the mark goes

#### Scenario: Something still waits
- **WHEN** a follow request waits and she has seen every mention
- **THEN** the mark stays until she answers the request

#### Scenario: Signed out
- **WHEN** no one is signed in
- **THEN** nothing is marked

### Requirement: How the mark looks on each platform
On Android, on the web and in desktop's narrow panel the mark SHALL be a small dot at the picture's top corner, near-white in a ring of the bar's own colour. Where a narrow web window keeps You in its menu, the menu's button SHALL carry the dot. Desktop's wide panel SHALL show the count at the row's trailing end instead, as it does for clubs. On iOS it SHALL be the system's own badge with the count, on the tab bar and in the iPad's sidebar. Where new items number more than 100, the count SHALL read 100+.

#### Scenario: An Android phone
- **WHEN** the Inbox holds something on an Android phone
- **THEN** a near-white dot ringed in dusk sits at the corner of the picture on You

#### Scenario: Desktop's two panels
- **WHEN** the count is 3 and the athlete narrows the desktop window under 840dp
- **THEN** the 3 beside You becomes the dot

#### Scenario: An iPhone
- **WHEN** the count is 3 on an iPhone
- **THEN** the You tab has the system's badge with 3

### Requirement: When the mark is brought up to date
The count behind the mark SHALL be read when a session opens, when the app returns to the foreground, and at least every 5 minutes while it is in the foreground, and never while it is in the background. An answer given or items seen on this device SHALL change it at once. A read that fails SHALL leave the mark as it was. The profile's entry, the Inbox and the mark SHALL agree.

#### Scenario: Left open on a desktop
- **WHEN** the desktop app stays open and someone mentions alice
- **THEN** You is marked within about 5 minutes, without her doing anything

#### Scenario: Offline
- **WHEN** the count can't be read
- **THEN** the mark stays as it was and nothing says it failed
