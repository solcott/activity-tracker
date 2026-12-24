# feed/comments Specification

## MODIFIED Requirements

### Requirement: The Comments screen opens by link
The Comments screen SHALL have the path of its subject's page followed by `/comments`, and opening it by link SHALL put the subject's page under it. How the screen was reached, such as with its field focused, SHALL NOT be part of its path. A comment it was opened at SHALL be (A comment has a link of its own).

#### Scenario: Activity comments link
- **WHEN** the Comments screen of `at://did:plc:abc/app.activitytracker.feed.activity/3kx` is written as a link
- **THEN** its path is `/profile/did:plc:abc/activity/3kx/comments`, and opening it shows the Comments screen over that activity's page

#### Scenario: Post comments link
- **WHEN** the Comments screen of a post is written as a link
- **THEN** its path is `/profile/{did}/post/{rkey}/comments`

## ADDED Requirements

### Requirement: A comment has a link of its own
A comment or reply on an activity or a post SHALL have the path of its Comments screen followed by `/{commenter's DID}/{rkey}`, and one in a club discussion the discussion's path followed by `/comments/{commenter's DID}/{rkey}`. Opening it SHALL show the comments with that one scrolled to and highlighted for a moment, its thread open if it is a reply, the comments before it above it, and the keyboard closed. A screen reader SHALL land on it.

#### Scenario: A comment far down
- **WHEN** alice opens a link to the 70th comment on a ride
- **THEN** the Comments screen shows it highlighted, with the 69th above it

#### Scenario: A reply past a thread's first ones
- **WHEN** the link names the ninth reply in a thread
- **THEN** the thread shows its replies up to that one at least, with it highlighted

#### Scenario: Reduced motion
- **WHEN** the device asks for reduced motion
- **THEN** the screen opens already at the comment, and the highlight goes without fading

#### Scenario: Coming back to it
- **WHEN** she goes from there to a profile and back
- **THEN** the comments are where she left them, and nothing is highlighted again

### Requirement: A linked comment that can't be shown
When the comment a link names isn't there for the viewer, the Comments screen SHALL show the rest as usual, with one line saying that the comment isn't available. The line SHALL be the same whether it was deleted, was hidden or was never theirs to read.

#### Scenario: Deleted since
- **WHEN** alice opens a mention that was deleted a moment ago
- **THEN** the Comments screen shows the ride's comments from the start, and says the comment isn't available
