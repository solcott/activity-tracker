# clubs/club-feed

## MODIFIED Requirements

### Requirement: The club page's header on Feed
Every viewer SHALL see the same full header on every tab (`clubs/club-page`), followed on every tab but About by a member's club week (in a wide window the week is in the trailing column on every tab). The header and the week SHALL scroll away with the view, the tab control SHALL pin under the bar once it reaches it, and the bar SHALL take the club's name once the header has gone. In a wide window the header SHALL run across the page and scroll away with it, over two columns: the tab control and its view, and a trailing column holding the club's week or a visitor's goals. With nothing for the trailing column, the view SHALL take one readable column.

#### Scenario: Scrolling the feed
- **WHEN** a member scrolls their club's feed
- **THEN** the header and the club's week scroll away, the tab control stays under the bar, and the bar shows the club's name

#### Scenario: Scrolling the board
- **WHEN** a member scrolls their club's leaderboard
- **THEN** the control stays under the bar and the header stays out of view

#### Scenario: Scrolling threads
- **WHEN** a member scrolls their club's threads
- **THEN** the control stays under the bar and the header stays out of view

#### Scenario: Scrolling events
- **WHEN** a member scrolls their club's events
- **THEN** the control stays under the bar and the header stays out of view

#### Scenario: Non-member scrolls About
- **WHEN** a non-member scrolls a club's About
- **THEN** the header, with the main action, scrolls away and the control stays under the bar

#### Scenario: Wide window
- **WHEN** a member opens their club on a tablet in landscape
- **THEN** the header runs across the page with the Member menu in the bar, Feed and its control are under it, and the club's week is in the trailing column
