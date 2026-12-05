## MODIFIED Requirements

### Requirement: The club page's Feed
The club page SHALL offer Feed, Events, Discussions, Stats and About as one control, About holding About, Rules and Members. On compact widths the control's pills SHALL scroll in one row, keeping the selected one in view. A member SHALL land on Feed and a non-member on About. Each tab SHALL be offered only to viewers who may read it (Events: clubs/club-events; Discussions: confirmed members).

#### Scenario: Empty feed
- **WHEN** a viewer opens Feed and no activity in it is one they may see
- **THEN** it says "No activities you can see yet", drawing activities, when there are some, with the timeline's activity card

#### Scenario: Member opens their club
- **WHEN** a member opens their club
- **THEN** the page opens on the Feed tab, with Events, Discussions, Stats and About beside it

#### Scenario: Non-member
- **WHEN** a non-member opens a club that doesn't show its members and isn't Public
- **THEN** the page shows About, Rules and Members with no Feed, Events, Discussions or Stats tab

#### Scenario: Non-member of a club that shows members
- **WHEN** a signed-in non-member opens a club that shows its members
- **THEN** the page opens on About and offers Feed beside it, with no Discussions or Stats tab

#### Scenario: Non-member of a Public club
- **WHEN** a signed-in non-member opens a Public club
- **THEN** the page opens on About and offers Events beside it, with no Discussions or Stats tab

#### Scenario: Phone width
- **WHEN** a member opens Stats on a phone
- **THEN** the control scrolls so Stats is in view

### Requirement: The club page's header on Feed
On every tab but About, the club page's header SHALL fold into one identity row (avatar, name, place and members, and the main action), with the tab control pinned under the bar as the view scrolls. About SHALL keep the full header. In a wide window the control SHALL sit in the content pane beside the club's side pane.

#### Scenario: Scrolling the feed
- **WHEN** a member scrolls their club's feed
- **THEN** the tab control stays under the bar

#### Scenario: Scrolling the board
- **WHEN** a member scrolls their club's leaderboard
- **THEN** the control stays under the bar and the header stays folded

#### Scenario: Scrolling threads
- **WHEN** a member scrolls their club's threads
- **THEN** the control stays under the bar and the header stays folded

#### Scenario: Scrolling events
- **WHEN** a member scrolls their club's events
- **THEN** the control stays under the bar and the header stays folded
