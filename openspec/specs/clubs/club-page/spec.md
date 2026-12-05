# clubs/club-page Specification

## Purpose

Defines what athletes see of clubs in the clients: the Clubs tab, the club page in each membership state, creating a club, and the admin settings. These are drawn in each platform's own idiom from the shared design system.

## Requirements

### Requirement: A Clubs tab
The app SHALL have a Clubs top-level destination between Search and You, on every platform. In this order it SHALL show:
1. an Invites row with the count of pending club invites, when there are any, opening the Inbox (`graph/people-inbox`)
2. the clubs the athlete is a member of or has asked to join, with their role or "Pending"
3. club search
4. up to five public clubs near the start of the athlete's latest activity
5. Create club

With no clubs and no invites, search and Create club SHALL lead.

#### Scenario: New athlete
- **WHEN** an athlete with no clubs opens the Clubs tab
- **THEN** they see a line on what clubs are, club search and Create club

#### Scenario: Pending request
- **WHEN** Bob has asked to join an approval club
- **THEN** that club is in his list marked Pending

### Requirement: The club page follows membership state
The club page's one main action SHALL depend on the viewer's state:

| Viewer | Main action |
|---|---|
| Not a member, `open` club | Join |
| Not a member, `approval` club | Request to join, which becomes Requested with Cancel |
| Not a member, `invite` club | An "Invite only" note, or Accept and Decline when they hold an invite |
| Member | A Member menu with Leave, plus Invite people and Manage club for owners, admins and moderators |

A club that isn't public SHALL carry its visibility badge.

#### Scenario: Member menu
- **WHEN** a member opens their club
- **THEN** the page shows a Member menu instead of Join

### Requirement: The club page's content
The club page SHALL show:
- a header with the cover photo and home-area map together, either one alone filling the width, or a plain header when the club has neither
- the avatar, name, sports, place and member count
- About, Rules and Members sections

#### Scenario: No cover
- **WHEN** a club has a home area and no cover photo
- **THEN** the header shows the home-area map across its width

### Requirement: Creating a club
Create club SHALL ask for:
- a name
- at least one sport
- optionally a home place and area, an avatar, a cover and a description
- who can find the club: Public, Unlisted or Private, default Public
- who can join: Anyone, Approve requests or Invite only, default Approve requests
- for a Public or Unlisted club, "Show members to anyone", default off, saying that non-members then see only the members who choose to be listed

Create SHALL be disabled until there is a name and a sport. A failed create SHALL keep everything entered and say what failed.

#### Scenario: Missing sport
- **WHEN** an athlete has entered a name and no sport
- **THEN** Create club is disabled

#### Scenario: Private club
- **WHEN** an athlete chooses Private
- **THEN** Show members to anyone is not offered, and the club is created without it

#### Scenario: Creator's own listing
- **WHEN** an athlete creates a club with Show members to anyone on
- **THEN** they are asked once, as any member joining it is, whether non-members may see them in its list

### Requirement: Managing a club
An admin SHALL be able to:
- edit the club's about and profile
- approve and deny join requests
- make and remove moderators and members
- add, edit, reorder and delete rules

A moderator SHALL see only join requests and members. Each change SHALL be saved to the club's host at once, and a failure SHALL leave the earlier value shown and say what failed.

#### Scenario: Moderator
- **WHEN** a moderator opens Manage club
- **THEN** they see Join requests and Members & roles, and no profile, access or delete settings

#### Scenario: Offline
- **WHEN** an admin changes the join policy with no connection
- **THEN** the app says it couldn't save, and the earlier policy stays shown

### Requirement: Owners also manage admins and owners
An owner SHALL also be able to make and remove admins and owners, set the access choices (who can find the club, who can join, and for a Public or Unlisted club "Show members to anyone") and "Show this club in Activity Tracker", hand the club over, and delete the club. No one else SHALL be offered these.

#### Scenario: Admin's view
- **WHEN** an admin opens Manage club
- **THEN** they see no access choices, Hand over, Delete club, Make admin or Make owner

#### Scenario: Going Private
- **WHEN** an owner makes a club that shows its members Private
- **THEN** Show members to anyone is turned off and no longer offered, so making the club Public again doesn't show its members until an owner turns it back on

### Requirement: Clubs open from links
A club SHALL open from `/club/{handle or DID}`, and `/clubs/invites` SHALL open the Inbox over the Clubs tab, on the web app's own paths, the app's https links and the app's scheme. A club the AppView can't read SHALL open on an "Unavailable in Activity Tracker" state.

#### Scenario: Shared link
- **WHEN** someone opens a link to a public club
- **THEN** the app opens that club's page on the Clubs tab

### Requirement: Club screens load like every other screen
Every club screen SHALL load, fail and retry as ui/content-loading defines. On iOS, every club screen SHALL be drawn natively in SwiftUI in the shared screens' words.

#### Scenario: Load failure
- **WHEN** the club page fails to load
- **THEN** it shows the shared error with Retry
