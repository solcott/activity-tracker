# graph/mention-policy Specification

## Purpose

Lets each athlete decide who can mention them: anyone, people who follow them, or only mutuals, and says how that choice is kept, defaulted and applied wherever a text mentions someone.

## Requirements

### Requirement: An athlete chooses who can mention them
An athlete's mention policy SHALL be `public`, `followers` or `mutuals`, stored as `mentionPolicy` in their public `actor.profile` record. Choosing one SHALL write it, whatever the default is, and leave the rest of the profile as it was.

#### Scenario: Choosing Followers
- **WHEN** alice chooses Followers
- **THEN** her profile record gains `mentionPolicy: "followers"`, and nothing else in it changes

#### Scenario: Choosing the default
- **WHEN** alice, who has never chosen, picks Public and then Mutuals
- **THEN** her record says `mutuals`

### Requirement: Mutuals unless chosen
An account with no mention policy SHALL be treated as `mutuals`, or as `public` when it has declared itself an organization (`clubs/organization-accounts`). A value the app doesn't know SHALL be treated as `mutuals` for either.

#### Scenario: Never chosen
- **WHEN** bob has never opened the setting
- **THEN** only his mutuals can mention him

#### Scenario: An organization
- **WHEN** a trail organization's account has never chosen
- **THEN** anyone can mention it

#### Scenario: An unknown value
- **WHEN** an account's record says `mentionPolicy: "friends"`
- **THEN** only its mutuals can mention it

### Requirement: Whom each choice admits
`public` SHALL admit every account that uses the app. `followers` SHALL admit an account whose follow of the athlete is effective (`graph/follow-requests`). `mutuals` SHALL admit an account that follows the athlete effectively and that the athlete follows effectively. An account in a block with the athlete SHALL NOT be admitted by any of them.

#### Scenario: A follow waiting for approval
- **WHEN** bob approves followers and admits Followers, and alice's follow waits for his approval
- **THEN** alice can't mention him until he approves her

#### Scenario: One-way follow
- **WHEN** alice follows bob, he doesn't follow her, and he admits Mutuals
- **THEN** alice can't mention him

#### Scenario: A block under Public
- **WHEN** bob admits Public and has blocked alice
- **THEN** alice can't mention him

### Requirement: The rule is about the writer, and holds now
Whether a mention counts SHALL depend on who wrote it and who it names, not on who reads it, and SHALL follow the policy, follows, blocks and club memberships as they stand when it is read. Only in a club's description SHALL it also depend on the reader, so that it tells nobody who the club's members are (`clubs/club-page`). A change to any of them SHALL apply to mentions already written.

#### Scenario: Narrowed later
- **WHEN** alice's old comment mentions bob, and bob changes from Public to Mutuals without following her
- **THEN** "@bob.test" in it becomes plain text for everyone, alice included

#### Scenario: Widened again
- **WHEN** he changes back to Public
- **THEN** it is a link again

### Requirement: The setting is on Settings
Settings SHALL offer "Who can mention you" with Public ("Anyone on Activity Tracker"), Followers ("People who follow you") and Mutuals ("People you follow who follow you back"), opening in place, with the current choice as its summary. A change SHALL show at once and be saved like the other profile settings, also offline.

#### Scenario: Changing it
- **WHEN** alice opens "Who can mention you" and chooses Followers
- **THEN** the row's summary reads Followers, and no page opens

#### Scenario: Offline
- **WHEN** she changes it with no connection
- **THEN** it shows the new choice, and is saved once she is back online

#### Scenario: Not read yet
- **WHEN** her profile couldn't be read
- **THEN** the row isn't shown, rather than guessing a choice

### Requirement: The setting says what a refused mention does
The open setting SHALL say, in one line, that a mention links to the athlete's profile and that from anyone else their name stays plain text. A second line SHALL say that in their clubs, other members can always mention them. While the athlete doesn't approve followers, Followers SHALL carry the note the visibility pickers show, that anyone who follows them counts.

#### Scenario: Followers without approval
- **WHEN** alice, who doesn't approve followers, opens the setting
- **THEN** it notes that anyone who follows her can mention her under Followers

#### Scenario: What a club changes
- **WHEN** Dana opens the setting with Mutuals chosen
- **THEN** it says that people in their clubs can mention them there, whatever they choose

### Requirement: Clubmates may mention each other in their club
In a club's threads and the comments on them, a confirmed member's mention of another confirmed member SHALL count whatever that member chose. It SHALL count only while both are confirmed members, also for mentions already written; once either has left or been banned, the choice of the person mentioned SHALL decide. A block between the two SHALL refuse it. Anywhere else being in a club together SHALL change nothing.

#### Scenario: In the club
- **WHEN** alice mentions Dana, a clubmate who admits only mutuals, in their club's thread
- **THEN** it is a link there, though neither follows the other

#### Scenario: Outside it
- **WHEN** alice mentions Dana in a comment on a ride
- **THEN** "@dana.test" is plain text

#### Scenario: Dana leaves
- **WHEN** Dana leaves the club
- **THEN** the mention in alice's thread becomes plain text, and is a link again if they rejoin

#### Scenario: Alice is banned
- **WHEN** the club bans alice, and Bob, whom her thread also mentions, admits everyone
- **THEN** Dana's name in it is plain text, and Bob's is still a link

#### Scenario: A block
- **WHEN** Dana blocks alice and both stay in the club
- **THEN** "@dana.test" in her thread is plain text for everyone who reads it

### Requirement: A club may mention its members
A mention in a club's description SHALL be the club's, not that of the manager who wrote it. It SHALL count for a confirmed member of the club, whatever they chose, and for any account that admits everyone. The choices of Followers and Mutuals SHALL admit no club. A block between the account mentioned and the club's own account SHALL refuse it, and a block with the manager SHALL NOT.

#### Scenario: A member
- **WHEN** the club's description mentions Dana, a member who admits only mutuals
- **THEN** the mention counts

#### Scenario: An organization
- **WHEN** it mentions Wasatch Trails, which isn't a member and admits everyone
- **THEN** the mention counts

#### Scenario: Dana leaves
- **WHEN** Dana leaves the club and the description still names them
- **THEN** their name in it is plain text for everyone

#### Scenario: Another manager
- **WHEN** Dana has blocked the admin who wrote the description, and not the club
- **THEN** the mention counts
