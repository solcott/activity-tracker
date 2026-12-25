# profile/profile-page Specification

## Purpose

Defines what the profile page shows and how it lays out: the identity header with its badges and sports, the counts, the About card holding only the details the viewer received, the audience marks only the athlete sees on their own profile, and the wide layout that puts the header beside the list. It also covers how the sports and join date are served and edited.

## Requirements

### Requirement: The header says who the athlete is
The profile header SHALL show the athlete's avatar beside their display name, with their handle under it when they have a display name, followed by the labels' notices, their bio, with its mentions as links, and the sports they list. It SHALL show "Follows you" when the athlete effectively follows the viewer, never on the viewer's own profile, and "Approves followers" when the athlete's follow policy is approve.

#### Scenario: A mutual's profile
- **WHEN** bob opens alice's profile and alice follows bob back
- **THEN** the header shows "Follows you" under alice's name

#### Scenario: Own profile
- **WHEN** alice opens her own profile
- **THEN** the header shows no "Follows you" badge

#### Scenario: Sports listed
- **WHEN** alice's profile record lists run and ride
- **THEN** her header shows a Run chip and a Ride chip, in that order

#### Scenario: Signed out
- **WHEN** someone who isn't signed in reads erin's bio on the web, which mentions bob, who hides their profile from people who aren't
- **THEN** "@bob.test" is plain text for them

### Requirement: Counts lead with their figures
The profile SHALL show the activity, follower and following counts as figures set larger and heavier than their labels. Followers and Following SHALL open their lists.

#### Scenario: Opening followers
- **WHEN** the viewer taps the Followers count
- **THEN** the athlete's followers list opens

### Requirement: The About card shows only what the viewer received
The About card SHALL show one row for each detail in the profile view the viewer received: location, age (from the birth date), gender, height, weight, training thresholds (the default FTP, max, threshold and resting heart rate that are set; never a sport's override or the history) and when the athlete joined (the profile record's `createdAt`, by month). It SHALL show no row for a detail the viewer did not receive, and no card when there are none.

#### Scenario: A one-way follower
- **WHEN** carol follows alice, alice keeps her weight as Mutuals and her gender as Followers, and carol opens alice's profile
- **THEN** the About card shows alice's gender and no weight row

#### Scenario: Nothing permitted
- **WHEN** a viewer who doesn't follow alice opens her profile and alice has no public details or join date
- **THEN** no About card shows

### Requirement: Only the athlete sees who may see each detail
On the athlete's own profile, each About row for a non-public detail SHALL say who may see it (Followers, Mutuals or Only me), as read from the athlete's own tier spaces, with a note under the card. No other viewer's profile SHALL carry these marks, and a viewer's client SHALL NOT read the viewer's own tier spaces for someone else's profile. When the athlete's own visibilities can't be read, the rows SHALL show without marks.

#### Scenario: Own profile with mixed visibilities
- **WHEN** alice keeps her location Public, her weight as Mutuals and her birth date as Only me, and opens her own profile
- **THEN** the weight row says Mutuals, the age row says Only me, and the location row has no mark

#### Scenario: Someone else's profile
- **WHEN** bob, alice's mutual, opens her profile
- **THEN** no row carries a mark

#### Scenario: Old session
- **WHEN** alice's session predates the `space:` scope and she opens her own profile
- **THEN** her public details show unmarked, with no error

### Requirement: Wide windows put the header beside the list
From an Expanded width (840dp wide and 500dp tall) on Android, desktop and web, and from 840 points at a regular width on iOS, the header, counts, actions and About card SHALL sit in a 400dp pane scrolling on its own beside the Activities and Posts list.

#### Scenario: Desktop window
- **WHEN** the profile opens in a desktop window 1200dp wide
- **THEN** the header shows in a pane on the leading side and the activities list beside it

### Requirement: Sports and join date are served and edited
`getProfile` SHALL serve the profile record's `sports` (at most 16 distinct, non-blank tokens of at most 64 characters) and `createdAt` (left out when it is later than when it was indexed). Edit profile SHALL let the athlete pick up to 16 sports, saved to the public profile record, and SHALL say that everyone sees them.

#### Scenario: Picking sports
- **WHEN** alice picks Run and Ride in edit profile and saves
- **THEN** her profile record's `sports` is `["run", "ride"]` and her profile shows both chips

#### Scenario: A record dated ahead
- **WHEN** a profile record's `createdAt` is later than when the AppView indexed it
- **THEN** `getProfile` serves no `createdAt`

### Requirement: Edit profile saves from the save bar
Edit profile SHALL save from the save bar (`ui/card-pages`), naming what changed by the titles the form shows: Photo, Display name, Bio, Sports, each detail and Approve followers. It SHALL name at most three, then how many more. Save SHALL be unavailable until the profile has loaded, while nothing has changed and while saving.

#### Scenario: Several changes
- **WHEN** alice changes her photo, display name, bio and location
- **THEN** the bar reads "4 changes" over "Photo, Display name, Bio and 1 more"

### Requirement: The profile's Goals card
The profile SHALL show a Goals card after the About card when the viewer is served at least one of the athlete's goals that is in progress (`goals/goal-records`):
- on the athlete's own profile, a line with this week's sentence ("This week: 18 km and 1 run to go") when they have a weekly goal in progress;
- a row per goal in progress, at most three, with its name, its progress bar and, on the athlete's own profile, who may see it;
- All goals, opening the Goals page.
Progress SHALL be what the viewer is served (`goals/goal-progress`). Another viewer SHALL see no sentence and no visibility marks, and SHALL see no card when they are served no goal.

#### Scenario: The athlete's own profile
- **WHEN** the athlete with an Only me weekly goal and a Followers December goal opens their profile
- **THEN** the Goals card shows "This week: 18 km and 1 run to go", both goals with their bars marked Only me and Followers, and All goals

#### Scenario: A follower's view
- **WHEN** a follower opens the same profile
- **THEN** the Goals card shows only the December goal with the progress the follower is served, with no sentence

#### Scenario: Nothing to show
- **WHEN** someone who doesn't follow the athlete opens a profile whose goals are all Only me or Followers
- **THEN** there is no Goals card

### Requirement: The header shows outside verification and withheld names
The profile header SHALL show a counted outside verification as the "Verified by" chip in its badge row, and, to the athlete alone, a paused one (`identity/outside-verifications`). When the athlete's name is withheld, the header SHALL show the handle as the name with the Name reserved chip (`identity/reserved-names`).

#### Scenario: Verified athlete
- **WHEN** a viewer opens Maya's profile, verified by Bluesky
- **THEN** the header shows "✓ Verified by Bluesky" in its badge row

#### Scenario: Withheld athlete name
- **WHEN** a viewer opens the profile of an athlete named "Specialized" who owns no reservation
- **THEN** the header shows their handle as the name with the Name reserved chip

### Requirement: Edit profile warns about a reserved name
Edit profile SHALL check the name against reservations shortly after typing stops, and while it is reserved for someone else SHALL show under the name field, in the warning tone, that the name is reserved and that unless the account belongs to that organization it will show as its handle. Save SHALL stay enabled.

#### Scenario: Renaming to a reserved name
- **WHEN** an athlete changes their name to "Specialized"
- **THEN** the field shows the warning with their handle, and Save stays enabled

### Requirement: The profile's Climbing card
The profile SHALL show a Climbing card after the Goals card (or where it would be) when the viewer is served at least one of the athlete's sends in the last 12 months (`climbing/route-ticks`): the hardest route and the hardest boulder as figures (each left out without one), a still mini-pyramid of the system with the most sends, and a line counting the sends ("47 sends in 12 months"), the whole card opening the pyramid page. A viewer served no send SHALL see no card.

#### Scenario: A follower's view
- **WHEN** a follower opens alice's profile and may see 47 of her sends from the last 12 months
- **THEN** the Climbing card shows 5.12a Hardest route, V5 Hardest boulder, the mini-pyramid and "47 sends in 12 months"

#### Scenario: Ticks all private
- **WHEN** a stranger opens a profile whose climbs' Ticks are all Only me
- **THEN** there is no Climbing card

### Requirement: A bio may mention people and places
The bio's field on Edit profile SHALL take mentions (`feed/mentions`), saved in the public profile record beside the bio and always together with it. The bio that onboarding starts from the athlete's Bluesky profile SHALL be plain text.

#### Scenario: Naming a home trail
- **WHEN** erin writes "Mostly on Wiggly Woods", with the trail picked from the list, and saves
- **THEN** the trail is a link in the bio on their profile, for everyone who may open it

#### Scenario: Only the name changes
- **WHEN** erin changes their display name and saves
- **THEN** the bio's mentions are as they were

#### Scenario: Two devices
- **WHEN** erin's phone, offline since before the bio was rewritten on their desktop, sends a change to their photo
- **THEN** the bio and its mentions stay as the desktop saved them
