## MODIFIED Requirements

### Requirement: The club page's Feed
The club page SHALL offer Feed, Discussions, Stats and About as a segmented control, About holding About, Rules and Members. A member SHALL land on Feed and a non-member on About, and Feed, Discussions and Stats SHALL be offered only to viewers who may read the feed. The feed SHALL draw each activity with the timeline's activity card, load and page as every list does, and with nothing to show say "No activities you can see yet".

#### Scenario: Member opens their club
- **WHEN** a member opens their club
- **THEN** the page opens on the Feed tab, with Discussions, Stats and About beside it

#### Scenario: Non-member
- **WHEN** a non-member opens a club whose members are Members only
- **THEN** the page shows About, Rules and Members with no Feed, Discussions or Stats tab

### Requirement: The club page's header on Feed
On Feed, Discussions and Stats, the club page's header SHALL fold into one identity row (avatar, name, place and members, and the main action), with the Feed, Discussions, Stats and About control pinned under the bar as the view scrolls. About SHALL keep the full header. In a wide window the control SHALL sit in the content pane beside the club's side pane.

#### Scenario: Scrolling the feed
- **WHEN** a member scrolls their club's feed
- **THEN** the Feed, Discussions, Stats and About control stays under the bar

#### Scenario: Scrolling the board
- **WHEN** a member scrolls their club's leaderboard
- **THEN** the control stays under the bar and the header stays folded

#### Scenario: Scrolling threads
- **WHEN** a member scrolls their club's threads
- **THEN** the control stays under the bar and the header stays folded
