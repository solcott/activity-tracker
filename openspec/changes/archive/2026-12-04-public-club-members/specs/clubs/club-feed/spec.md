# Spec Delta

## MODIFIED Requirements

### Requirement: Who may read a club feed
A club feed SHALL be served to the club's confirmed members, and to a signed-in non-member who may see a club that shows its members. To anyone else, and for a club taken down or that the AppView can't fully read (Limited or Unavailable), it SHALL be refused as it is for the club's members.

#### Scenario: Members only
- **WHEN** a non-member asks for the feed of a club that doesn't show its members
- **THEN** the AppView refuses it

#### Scenario: Members listed to anyone
- **WHEN** a signed-in non-member asks for the feed of a club that shows its members
- **THEN** they get the feed, holding only listed members' activities they can already see

### Requirement: The club page's Feed
The club page SHALL offer Feed, Stats and About as a segmented control, About holding About, Rules and Members. A member SHALL land on Feed and a non-member on About. Feed SHALL be offered only to viewers who may read the feed, and Stats only to viewers who may read the stats. The feed SHALL draw each activity with the timeline's activity card, load and page as every list does, and with nothing to show say "No activities you can see yet".

#### Scenario: Member opens their club
- **WHEN** a member opens their club
- **THEN** the page opens on the Feed tab, with Stats and About beside it

#### Scenario: Non-member
- **WHEN** a non-member opens a club that doesn't show its members
- **THEN** the page shows About, Rules and Members with no Feed or Stats tab

#### Scenario: Non-member of a club that shows members
- **WHEN** a signed-in non-member opens a club that shows its members
- **THEN** the page opens on About and offers Feed beside it, with no Stats tab

### Requirement: Club feed settings
Settings SHALL have a Clubs page holding:
- the default "Show my activities in club feeds"
- the default "List me in club stats"
- for each club the athlete is in, a strip whose summary names that club's choices, opening to a Feed switch, a Stats switch and, for a club that shows its members, a "Show me to non-members" switch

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

#### Scenario: Listing offered only where it applies
- **WHEN** an athlete is in one club that shows its members and one that doesn't
- **THEN** only the first club's strip offers Show me to non-members

### Requirement: Club choices in the Member menu
A member's Member menu on the club page SHALL offer "Show my activities here" and "List me in this club's stats", and, in a club that shows its members, "Show me to non-members", which are the same per-club choices as Settings → Clubs.

#### Scenario: Stats from the club page
- **WHEN** a member turns off List me in this club's stats in the Member menu
- **THEN** Settings → Clubs shows that club's strip as not in stats

#### Scenario: Listing from the club page
- **WHEN** a member turns on Show me to non-members in the Member menu
- **THEN** non-members see them in that club's member list, and Settings → Clubs shows the switch on

## ADDED Requirements

### Requirement: A non-member's club feed holds listed members only
A club feed served to a non-member SHALL hold only the activities of members who chose to be listed in that club, each under the same rules as for a member (tier, blocks, mutes, labels, kept off club feeds), so that the feed reveals no membership the member list doesn't.

#### Scenario: Unlisted member's public activity
- **WHEN** Bob, a member not listed in a club that shows its members, saves a Public activity
- **THEN** it shows in members' view of the club feed and not in a non-member's
