## ADDED Requirements

### Requirement: One floating button, for Record
A page SHALL show at most one floating action button, and only Feed SHALL have one: Record, on Android, while recording is offered. On iOS Record SHALL stay in Feed's add menu, and desktop and web, which don't record, SHALL show none.

#### Scenario: Android feed
- **WHEN** an athlete opens Feed on an Android phone
- **THEN** Record is the page's one floating button, and no other page shows one

#### Scenario: iOS feed
- **WHEN** an athlete opens Feed on an iPhone
- **THEN** no floating button shows, and Record is in the add menu

### Requirement: Adding to a page's own list sits in its bar
A page that lists things the athlete adds now and then (Feed's activities and posts, Gear, Clubs) SHALL offer adding them as one add icon in its top bar, named for what it adds, so it is in reach without scrolling however long the list. An empty list SHALL also offer it as an outlined button under its empty line.

#### Scenario: Many clubs
- **WHEN** an athlete in twelve clubs opens Clubs
- **THEN** Create club is the add icon in the bar beside Search, reachable without scrolling

#### Scenario: Screen reader
- **WHEN** VoiceOver or TalkBack focuses Gear's add icon
- **THEN** it reads "Add gear"

### Requirement: Making something leads its page
A page whose main act for the viewer is making something (a club's Events for its organisers, Discussions for its members) SHALL lead its list with that action as the page's one filled button.

#### Scenario: Organiser on Events
- **WHEN** an organiser opens a club's Events
- **THEN** New event is a filled button above the list, and no other filled button shows there

### Requirement: Growing a card's list is its last row
A list inside a card that the athlete grows (a collection's items, a gear item's components, Gear's collections, Training zones' sports) SHALL end with an add row: the add icon and its label in the action colour, as a row of the card, never a button floating after the card.

#### Scenario: Add a sport
- **WHEN** an athlete opens Training zones
- **THEN** Add a sport is the last row of the sports card, drawn as New collection is on Gear

### Requirement: A row's own action is an outlined pill
An action on the person or thing a row shows (Unblock, Remove, Add, Invite, Revoke, Un-ignore, Forget) SHALL be an outlined pill at the row's trailing edge. A text button SHALL be used for a row's action only in dense status rows, such as an upload's Cancel and Send again.

#### Scenario: Sensors
- **WHEN** an athlete opens Sensors with a paired heart rate strap
- **THEN** its Forget is an outlined pill, as Un-ignore is on Ignored devices

#### Scenario: Uploads
- **WHEN** an upload is waiting in the queue
- **THEN** its Cancel is a text button in the row's status line

### Requirement: A section's action sits in its heading
An action on a whole section (Invite people, Post to several) SHALL be a text button in the section heading's trailing slot, on both platforms.

#### Scenario: Post to several on iOS
- **WHEN** a steward opens Our trails on an iPhone
- **THEN** Post to several is the Closed or Open heading's trailing text button, drawn as Invite people is in Manage club

### Requirement: Badges say a role or a state
A small badge SHALL be one of two kinds. A role badge (Owner, Admin, Moderator, Mutual, Follows you, the viewer's own answer) SHALL keep the quiet neutral fill. A status badge (Pending, Cancelled, Time changed, Full, Retired, a trail's Open) SHALL take the tonal notice fill with its own icon; only a closure or a failure SHALL take the error tint. Neither SHALL be violet, amber or a trail-sign colour.

#### Scenario: A club row
- **WHEN** an athlete's Clubs lists one club they own and one they asked to join
- **THEN** Owner shows in the quiet role badge, and Pending in the tinted status badge with its icon

#### Scenario: Retired gear
- **WHEN** an athlete opens a retired pair of shoes
- **THEN** Retired shows as a status badge, not a role badge
