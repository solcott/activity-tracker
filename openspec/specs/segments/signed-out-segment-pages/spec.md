# segments/signed-out-segment-pages Specification

## Purpose

What a segment's page and a trail's page show on the web to a visitor who isn't signed in: the place itself, its conditions and its boards ranked from Public efforts, with nothing of the viewer and every act asking to sign in.

## Requirements

### Requirement: A segment opens signed out on the web
On the web, a visitor who isn't signed in and opens a link to a segment (`/segment/{actor}/{rkey}`) SHALL see that segment's page when the AppView serves the segment to a viewer who isn't signed in. Its leaderboard, Mayors, efforts and map pages SHALL keep waiting for sign-in.

#### Scenario: Shared climb
- **WHEN** a visitor who isn't signed in opens a link to the "Lone Peak climb" segment on the web
- **THEN** the segment's page shows, with no sign-in form in front of it

#### Scenario: Full leaderboard
- **WHEN** the visitor opens a link to that segment's leaderboard page
- **THEN** the front page shows with the shared-link notice

### Requirement: The signed-out segment page shows the place
The signed-out segment page SHALL show, in the Segment page's order, its heading and trails, sign, map, elevation profile, figure row, official status and conditions, what's along the way, its rapids, and its steward, as served to a viewer who isn't signed in. It SHALL show no star, goal, own efforts or Add photos control. Its conditions SHALL offer Report conditions, shown whether or not the segment has reports, which asks to sign in.

#### Scenario: Parts shown
- **WHEN** a visitor opens an active run with an official status and two amenities along the way
- **THEN** the heading, sign, map, elevation profile, figure row, status, conditions and amenities show in the Segment page's order

#### Scenario: Own parts absent
- **WHEN** a visitor opens any segment
- **THEN** no Star, Set a goal, Your efforts or Add photos control shows, and Report conditions shows

### Requirement: The signed-out boards row shows the leaderboard alone
On a segment that has a boards row, the signed-out page SHALL show only the Leaderboard card, across the whole row, with its leader and time from the board served to a viewer who isn't signed in, and no line about the viewer's own place. It SHALL show no Mayor card. With no effort on that board, the row SHALL be absent.

#### Scenario: Leader shown
- **WHEN** Kate leads an active climb with a Public effort of 14:02
- **THEN** the boards row is the Leaderboard card alone, naming Kate and 14:02, with no "Your place" line

#### Scenario: No Mayor
- **WHEN** the same climb has a Mayor on the signed-in page
- **THEN** the signed-out page shows no Mayor card and no placeholder for it

#### Scenario: Ranked track
- **WHEN** a visitor opens a ranked cycle circuit led by a 2:58.1 lap
- **THEN** the Leaderboard card reads "Best laps" with the leader and 2:58.1, across the row

### Requirement: Signed-out boards rank Public efforts only
A board served to a viewer who isn't signed in SHALL rank only Public efforts on Public activities, and SHALL leave out athletes who opted out of signed-out viewing (`profile/signed-out-visibility`), who keep off leaderboards, whose accounts aren't served, and efforts on taken-down activities, as it does for a stranger with no follows.

#### Scenario: Followers effort
- **WHEN** ben's fastest effort is on a Followers ride and his next is on a Public ride
- **THEN** the signed-out board ranks ben by his Public effort

#### Scenario: Opted-out leader
- **WHEN** the fastest Public effort is dan's and dan opted out of signed-out viewing
- **THEN** the signed-out board's leader is the next athlete

### Requirement: A trail opens signed out on the web
On the web, a visitor who isn't signed in and opens a link to a trail (`/trail/{actor}/{rkey}`) SHALL see that trail's page when the AppView serves the trail to a viewer who isn't signed in. Its reports and photos pages SHALL keep waiting for sign-in.

#### Scenario: Shared trail
- **WHEN** a visitor who isn't signed in opens a link to "Ann's" trail on the web
- **THEN** the Trail page shows, with no sign-in form in front of it

### Requirement: The signed-out Trail page shows the trail
The signed-out Trail page SHALL show its sign, path and map, official status, photo, description, steward, conditions, what's along the way, and its segments by segment group, with the browse sport filter, as served to a viewer who isn't signed in. Each row SHALL show its board's leader from the signed-out board and no "You:" line.

#### Scenario: Rows
- **WHEN** Kate leads a row's segment with a Public effort of 4:31
- **THEN** that row ends with 4:31 and Kate's handle, and no row has a "You:" line

### Requirement: Segment and trail pages' sign-in card
The signed-out segment and Trail pages SHALL each show one sign-in card titled "Find your place on {name}", saying that signing in shows their own efforts and place and lets them report conditions, and that Activity Tracker keeps their training in their own ATProto account, with Sign in and Create an account as on the activity page's card. It SHALL follow the boards row on a segment and the conditions on a trail. Its buttons SHALL ask with the leaderboard's reason on a segment ("Sign in to see the leaderboard") and the general one on a trail ("Sign in to see more"), which has no board of its own.

#### Scenario: Segment card
- **WHEN** a visitor opens the "Lone Peak climb" segment in a 1440dp window
- **THEN** the card titled "Find your place on Lone Peak climb" sits in the side pane after the boards row

#### Scenario: Segment without a boards row
- **WHEN** the visitor opens a lift
- **THEN** the card follows the figure row

#### Scenario: Trail card
- **WHEN** the visitor chooses Create an account on a trail's card
- **THEN** the front page opens headed "Sign in to see more"

### Requirement: Acting on a segment or trail page asks to sign in
On a signed-out segment or Trail page, every act and every link to a page that doesn't open signed out (a board, an effort, an athlete, a photo, report conditions) SHALL ask to sign in by the signed-out pages' pattern. Report conditions' ask SHALL read "Sign in to report conditions", the Leaderboard card's "Sign in to see the leaderboard", and any other "Sign in to see more".

#### Scenario: Report conditions
- **WHEN** the visitor chooses Report conditions on a segment
- **THEN** the front page's sky reads "Sign in to report conditions", and back returns to the segment

#### Scenario: Leaderboard card
- **WHEN** the visitor chooses the Leaderboard card
- **THEN** the front page's sky reads "Sign in to see the leaderboard", and back returns to the segment

#### Scenario: Segment row on a trail
- **WHEN** the visitor chooses a segment row on a Trail page
- **THEN** that segment's signed-out page opens, as its own link would

### Requirement: A segment or trail that can't show signed out asks to sign in as before
A link to a segment or trail the AppView doesn't serve to a viewer who isn't signed in (a segment whose creator opted out, a segment or trail taken down, of an account that isn't served, or gone; a trail is the segment importer's and the same for every viewer) SHALL show the front page with the shared-link notice, the same for every reason.

#### Scenario: Gone
- **WHEN** a visitor opens a link to a deleted segment
- **THEN** the front page shows "Someone shared a place with you", the same as for any segment not served signed out
