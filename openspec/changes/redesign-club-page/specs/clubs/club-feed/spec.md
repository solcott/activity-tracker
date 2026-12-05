## MODIFIED Requirements

### Requirement: The club page's header on Feed
On every tab but About, a member SHALL see the club as one identity row (avatar, name, place and members, and the main action), followed by the This week card (clubs/club-page). A non-member, and every viewer on About, SHALL see the full header with the main action under it. The identity row, the This week card and the full header SHALL scroll away with the view, the tab control SHALL pin under the bar once it reaches it, and the bar SHALL take the club's name once the header has gone. In a wide window the full header, the main action and the This week card SHALL stay in the club's side pane, and the control SHALL sit in the content pane beside it.

#### Scenario: Scrolling the feed
- **WHEN** a member scrolls their club's feed
- **THEN** the identity row and This week card scroll away, the tab control stays under the bar, and the bar shows the club's name

#### Scenario: Scrolling the board
- **WHEN** a member scrolls their club's leaderboard
- **THEN** the control stays under the bar and the header stays folded

#### Scenario: Scrolling threads
- **WHEN** a member scrolls their club's threads
- **THEN** the control stays under the bar and the header stays folded

#### Scenario: Scrolling events
- **WHEN** a member scrolls their club's events
- **THEN** the control stays under the bar and the header stays folded

#### Scenario: Non-member scrolls About
- **WHEN** a non-member scrolls a club's About
- **THEN** the full header and the main action scroll away and the control stays under the bar

#### Scenario: Wide window
- **WHEN** a member opens their club on a tablet in landscape
- **THEN** the side pane shows the full header, the Member menu and the This week card, and the content pane shows the control and Feed
