# Spec Delta

## MODIFIED Requirements

### Requirement: The club page's Feed
The club page SHALL offer Feed, Stats and About as a segmented control, About holding About, Rules and Members. A member SHALL land on Feed and a non-member on About, and Feed and Stats SHALL be offered only to viewers who may read the feed. The feed SHALL draw each activity with the timeline's activity card, load and page as every list does, and with nothing to show say "No activities you can see yet".

#### Scenario: Member opens their club
- **WHEN** a member opens their club
- **THEN** the page opens on the Feed tab, with Stats and About beside it

#### Scenario: Non-member
- **WHEN** a non-member opens a club whose members are Members only
- **THEN** the page shows About, Rules and Members with no Feed or Stats tab

### Requirement: The club page's header on Feed
On Feed and Stats, the club page's header SHALL fold into one identity row (avatar, name, place and members, and the main action), with the Feed, Stats and About control pinned under the bar as the view scrolls. About SHALL keep the full header. In a wide window the control SHALL sit in the content pane beside the club's side pane.

#### Scenario: Scrolling the feed
- **WHEN** a member scrolls their club's feed
- **THEN** the Feed, Stats and About control stays under the bar

#### Scenario: Scrolling the board
- **WHEN** a member scrolls their club's leaderboard
- **THEN** the control stays under the bar and the header stays folded

### Requirement: Club feed settings
Settings SHALL have a Clubs page holding:
- the default "Show my activities in club feeds"
- the default "List me in club stats"
- for each club the athlete is in, a strip whose summary names both of that club's choices, opening to a Feed switch and a Stats switch

Each choice SHALL be saved at once, and when a save fails SHALL show the earlier value with what failed.

#### Scenario: Both choices summarised
- **WHEN** an athlete is in a club's feed and not in its stats
- **THEN** that club's strip summary says so

#### Scenario: From the club page
- **WHEN** a member turns off Show my activities here in the Member menu
- **THEN** Settings → Clubs shows that club's Feed switch off

#### Scenario: Save fails
- **WHEN** a per-club switch can't be saved
- **THEN** it returns to its earlier value and the page says it couldn't save

## ADDED Requirements

### Requirement: Stats switches follow the default
While "List me in club stats" is off, each club's Stats switch in Settings → Clubs SHALL stay shown, dimmed, saying it is off for every club.

#### Scenario: Stats default off
- **WHEN** an athlete turns off List me in club stats
- **THEN** every club's Stats switch is dimmed and says it is off for every club

### Requirement: Club choices in the Member menu
A member's Member menu on the club page SHALL offer "Show my activities here" and "List me in this club's stats", which are the same per-club choices as Settings → Clubs.

#### Scenario: Stats from the club page
- **WHEN** a member turns off List me in this club's stats in the Member menu
- **THEN** Settings → Clubs shows that club's strip as not in stats
