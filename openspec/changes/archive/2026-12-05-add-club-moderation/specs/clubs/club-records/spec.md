## ADDED Requirements

### Requirement: A club's rules to whoever may join it
The AppView SHALL serve a club's rules, each rule's title and text alone, in `getClub` to any signed-in viewer who may see the club page: anyone for a Public or Unlisted club, and its members and invitees for a Private one. It SHALL serve nothing else from the club's `members` space to non-members.

#### Scenario: A non-member reads the rules before joining
- **WHEN** bob, signed in and not a member, opens Lone Peak Riders, a Public club with two rules and a members list shown only to members
- **THEN** `getClub` gives him both rules' titles and texts, and no member rows

#### Scenario: A Private club
- **WHEN** carol, neither a member nor invited, asks for a Private club
- **THEN** she gets no rules
