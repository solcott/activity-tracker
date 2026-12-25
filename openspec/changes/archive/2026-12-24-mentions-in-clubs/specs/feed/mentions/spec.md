## ADDED Requirements

### Requirement: In a club thread the list knows the club
In a new thread and in a comment on one, the list SHALL show the club's confirmed members, then at most two people who match and aren't in it, then places. A member's row SHALL say "Member" or their role, or in a comment that they started the thread or replied. Every member SHALL be selectable, whatever they chose for who can mention them. No place SHALL say how far away it is.

#### Scenario: A member who doesn't know the writer
- **WHEN** alice types "@da" in a Lone Peak Riders thread, where Dana is a member, admits only mutuals and doesn't follow alice
- **THEN** Dana's row says "Member", and picking it puts `@dana.test` in the text as a mention

#### Scenario: A club of thousands
- **WHEN** alice types "@da" in a club of 4,000 members
- **THEN** the list shows the best matches among them, as in any other field

### Requirement: Someone outside the club can't be picked in its threads
In a club's thread or a comment on one, someone who matches and isn't a confirmed member SHALL be dimmed, SHALL NOT be selectable, and SHALL say that they aren't in the club, whatever they chose for who can mention them. Someone in a block with the writer SHALL NOT be listed, member or not.

#### Scenario: Someone outside the club
- **WHEN** Dan, who isn't a member and admits everyone, also matches "@da"
- **THEN** his row is under Dana's, dimmed, says "Not in Lone Peak Riders", and choosing it does nothing

#### Scenario: A blocked member
- **WHEN** Dana has blocked alice
- **THEN** typing "@da" doesn't list them, and nothing says why

### Requirement: Right after @ in a club
With nothing typed after the @, a new thread's text SHALL suggest the club's owners, admins and moderators, in that order, each with their role, and a comment on a thread SHALL suggest the thread's author and then those who commented on it. The writer, and anyone who is no longer a member, SHALL NOT be among them. With nobody to suggest, no list SHALL show until the first letter. In a club's description no list SHALL show until the first letter.

#### Scenario: A new thread
- **WHEN** alice types @ in a new thread of a club that Bob owns and Carol moderates
- **THEN** the list offers Bob ("Owner") and Carol ("Moderator")

#### Scenario: She runs it alone
- **WHEN** alice owns the club and nobody else has a role in it
- **THEN** no list shows until she types a letter

#### Scenario: Answering in a thread
- **WHEN** bob types @ in a comment on alice's thread, which Carol commented on
- **THEN** the list offers alice ("Started this") and Carol ("Replied")

#### Scenario: The author has left
- **WHEN** alice has left the club since she wrote the thread
- **THEN** the list offers Carol alone

### Requirement: The list in a club's description
In a club's description the list SHALL show the club's confirmed members, then accounts that let everyone mention them, then places, and nobody else. It SHALL show the same for every member, whether or not they let non-members see them in the club. In Create club, where there are no members yet, it SHALL show such accounts and places.

#### Scenario: A member and a trail organization
- **WHEN** an admin types "@wa" in the description, which matches Wanda, a member, and Wasatch Trails, an organization that never chose who can mention it
- **THEN** the list offers Wanda, then Wasatch Trails

#### Scenario: Neither
- **WHEN** Walt also matches, isn't a member, and admits only mutuals
- **THEN** Walt isn't listed

#### Scenario: Members who chose differently
- **WHEN** Dana chose to be listed to non-members and Wanda didn't
- **THEN** their rows say the same, and nothing tells the admin of either choice

## MODIFIED Requirements

### Requirement: Texts that take mentions
These texts SHALL take mentions: a comment on an activity, a post or a club thread, an activity's description, a post's text, a bio, the note on a trail, crag or water spot report, a club thread's text, and a club's description. Each SHALL hold at most 20. No other text SHALL take them, titles included. A name in a text that came from a file, another service or another app SHALL stay plain text until the athlete picks it from the list.

#### Scenario: A description
- **WHEN** alice writes "Great lap with @bob.test on Wiggly Woods" as her ride's description, with both picked from the list, and saves
- **THEN** both are links on the ride's page

#### Scenario: A title
- **WHEN** she types "@bo" in the ride's title
- **THEN** no list opens

#### Scenario: An imported file's notes
- **WHEN** she imports a file whose notes read "with @bob.test"
- **THEN** the ride's description reads "with @bob.test" as plain text, and nobody is told of a mention

#### Scenario: A club thread
- **WHEN** alice types "@bo" in a new thread's title, and then in its text
- **THEN** the list opens for the text alone

### Requirement: Someone who can't be mentioned is listed with why
Outside a club's texts, a person who matches what was typed but doesn't admit the viewer's mention (`graph/mention-policy`) SHALL be listed dimmed, with the reason, and SHALL NOT be selectable. At most two SHALL show. Someone in a block with the viewer, either way, SHALL NOT be listed at all.

#### Scenario: Mutuals only
- **WHEN** alice types "@dan", and Dan admits only mutuals and doesn't follow her
- **THEN** Dan's row is dimmed and says "Only mutuals can mention Dan", and choosing it does nothing

#### Scenario: Blocked
- **WHEN** Dan has blocked alice
- **THEN** typing "@dan" doesn't list him, and nothing says why

### Requirement: The writer is told who won't see it
When someone mentioned isn't in the text's audience, the field SHALL say so in one line, above it in a comment and under it in a form, naming the person, or how many when more than one, and who can see it. In a form the line SHALL follow the audience as it is chosen, and count the mentions the text already had. It SHALL NOT stop the text being sent. Nothing SHALL be said when the audience is Public, as a bio's and a report's always is, in a club, or when the reason involves a block.

#### Scenario: Not a follower
- **WHEN** alice mentions Dana in a comment on Carol's Followers ride, and Dana doesn't follow Carol
- **THEN** a line reads "Dana won't see this. Only Carol's followers can.", and Send still works

#### Scenario: Two people
- **WHEN** she mentions Dana and Lee there, and neither follows Carol
- **THEN** the line says 2 people she mentioned won't see this

#### Scenario: Answering a narrower comment
- **WHEN** the ride is Public, Dana isn't in Carol's mutuals, and alice then chooses to answer a comment written for Mutuals
- **THEN** the line shows for Dana, and goes if she cancels the reply

#### Scenario: A block
- **WHEN** Dana follows Carol and Carol has blocked her
- **THEN** no line shows, and nothing tells alice of the block

#### Scenario: In a description
- **WHEN** alice mentions Dana, who isn't one of her mutuals, in a ride's description and sets the ride to Mutuals
- **THEN** a line under the description reads "Dana won't see this. Only your mutuals can.", and Save still works

#### Scenario: A quote
- **WHEN** she mentions Dana in a quote and chooses Followers, and Dana doesn't follow her
- **THEN** the line shows under the quote's text, and goes when she chooses Public

#### Scenario: In a club thread
- **WHEN** alice mentions Dana, a clubmate who follows nobody, in a thread
- **THEN** no line shows, since every member can read it

### Requirement: Who sees a person's mention as a link
A person's mention SHALL be served only while the account mentioned admits the writer's mention, or a club they share does (`graph/mention-policy`), no block stands between the two, and the reader may be shown the account. In a club's description it SHALL also depend on whether the reader is a member (`clubs/club-page`). It SHALL be judged each time the text is read. Otherwise the text SHALL be served without it, and nothing SHALL say why.

#### Scenario: The reader is blocked
- **WHEN** alice's comment mentions bob, and bob has blocked erin
- **THEN** erin reads "@bob.test" as plain text, and dave sees a link

#### Scenario: Signed out
- **WHEN** bob isn't shown to people who aren't signed in, and someone signed out reads the comment
- **THEN** "@bob.test" is plain text for them

#### Scenario: The account is gone
- **WHEN** bob's account has been deleted
- **THEN** "@bob.test" is plain text for everyone

#### Scenario: Clubmates who don't follow each other
- **WHEN** alice's thread mentions Dana, a member who admits only mutuals and isn't one of hers
- **THEN** every member reads "@dana.test" as a link
