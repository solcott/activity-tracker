# clubs/club-hosting Specification

## Purpose

Defines where clubs live and who may act for them: the app's own Atmosphere Groups host, how a club is provisioned, the roles every club the app creates starts with, the AppView's read-only `app` role, and the group sessions admins use to act as the club.

## Requirements

### Requirement: The app runs its own group host
The deployment SHALL run a pinned version of the Atmosphere Groups reference host beside the AppView, with the app's OAuth client allowed to provision groups on it. The local docker stack SHALL run the same pinned host, so creating and joining a club works end to end locally.

#### Scenario: Local stack
- **WHEN** the local stack is up and a signed-in athlete creates a club
- **THEN** the club is a group account on the local group host, and the app shows its page

### Requirement: Creating a club provisions a group in one step
Creating a club SHALL provision a group account on the app's group host for the creator, and SHALL write the club's `org.atgrp.about` and `org.atgrp.config` in its `meta` space, create its `app.activitytracker.space.club` space with the same readers as `meta`, and write its `app.activitytracker.club.profile` there. It SHALL make the creator a member holding the `owner` role.

#### Scenario: Created
- **WHEN** Alice creates "Lone Peak Riders" with sport Ride and the Approve requests policy
- **THEN** a group account exists with that about, `joinPolicy: approval` and sport Ride, and Alice is its owner

### Requirement: A failed create is retried, never duplicated
If any step of creating a club fails, the app SHALL report the failure and SHALL NOT show the club as created. Retrying SHALL complete the same club rather than provision a second one.

#### Scenario: Profile write fails
- **WHEN** provisioning succeeds but writing the club's profile fails
- **THEN** the app reports the failure, and retrying finishes the same club

### Requirement: Clubs start with fixed roles
Every club the app creates SHALL have these roles:
- `owner`: manages everything, roles, policies and deletion included, and assigns every role.
- `admin`: manages profile, memberships and moderation, and assigns `moderator`, `member` and `app`.
- `moderator`: manages memberships and assigns `member`.
- `member`: the default for those who join.
- `app`: reads the club's spaces only.

The app SHALL offer only the role changes the member's `canAssign` allows.

#### Scenario: Moderator promotes
- **WHEN** a moderator tries to make a member an admin
- **THEN** the app doesn't offer it, and the host would refuse it

#### Scenario: Admin removes an owner
- **WHEN** an admin tries to remove an owner, or take away another admin's role
- **THEN** the app doesn't offer it, and the host would refuse it

#### Scenario: App role and discussions
- **WHEN** the AppView holds only `app` and `member` in a club
- **THEN** it may read the club's discussion space, and the app never writes threads, comments or likes as the AppView

### Requirement: A club has one to three owners
A club the app created SHALL always have at least one owner and at most three. Only an owner SHALL be able to make or remove owners and admins, or delete the club. The app SHALL NOT let the last owner give up `owner`, be removed or leave. While a club has one owner, club settings SHALL say so and offer to hand the club over.

#### Scenario: Last owner
- **WHEN** a club's only owner tries to leave
- **THEN** the app asks them to hand the club over or make another owner first

#### Scenario: Fourth owner
- **WHEN** a club has three owners
- **THEN** no member is offered Make owner

### Requirement: Owners hand a club over
An owner SHALL be able to hand the club over to a confirmed member: the member becomes an owner and the caller gives up `owner`, keeping `admin` or leaving the club, as they choose. If the new owner's role can't be written, the caller SHALL keep `owner`. Only confirmed members SHALL be promoted. An athlete who isn't one yet SHALL be invited first and promoted after joining.

#### Scenario: Handed over
- **WHEN** Alice, the only owner, hands her club over to Bob and chooses to stay as admin
- **THEN** Bob is the club's owner and Alice is an admin

#### Scenario: Write fails
- **WHEN** making Bob owner fails during a hand-over
- **THEN** Alice is still owner and the app says the hand-over didn't happen

### Requirement: Stepping down ends acting as the club
When an athlete loses `owner` or `admin`, whether by stepping down, a hand-over or another owner's change, the club's host SHALL limit their sessions for the club account to their remaining roles, and SHALL end any app passwords and group tokens they created for the club; the app makes no revoking call for those.

#### Scenario: Former owner
- **WHEN** Alice hands the club over and leaves
- **THEN** Alice can no longer act as the club from any app, and app passwords she made for it no longer work

### Requirement: The app drops a group session it can no longer use
The athlete's own app SHALL drop its group session for the club, revoking it at the host, when they step down or hand over from it, the next time the host refuses it, or when the athlete opens the club and holds no role that acts as it.

#### Scenario: Removed on another device
- **WHEN** another owner makes Alice a plain member, and she then opens the club on a phone that still holds its group session
- **THEN** the app drops that session, and Manage club is no longer offered

### Requirement: The AppView reads clubs through the `app` role
At creation, the AppView SHALL ask to join the club with its own service auth, and the club SHALL admit it holding only the `app` and `member` roles, whatever the club's join policy. The AppView SHALL NOT count as a member: it SHALL be left out of member counts, member lists and every member-facing view.

#### Scenario: Member count
- **WHEN** a club has its creator and the AppView's `app` membership
- **THEN** its member count is 1

#### Scenario: Invite-only club
- **WHEN** Alice creates an invite-only club
- **THEN** the AppView is admitted with `app`, and the club's join policy is invite only once it is

### Requirement: Owners choose whether the app reads the club
An owner SHALL be able to turn the AppView's access off and on again as "Show this club in Activity Tracker". The app SHALL warn, before the owner turns it off, that the club's members and private details will stop showing in the app. Turning it on SHALL admit the AppView with `app` under any join policy.

#### Scenario: Access turned off
- **WHEN** an owner turns off "Show this club in Activity Tracker"
- **THEN** the AppView's membership is deleted, and after its last sync expires the club shows as limited or unavailable

### Requirement: Only the club brings the AppView back
Only creating the club and turning access on SHALL make the AppView ask to join a club it already knows (it may have seen the club's declaration on Jetstream first): the app SHALL send those `notifyClub`s with `join` and service auth the club's own account mints at its host, and the AppView SHALL ask to join a club it knows only when the caller is the club itself, treating anyone else's request to join again as a plain notice.

#### Scenario: A member can't bring the AppView back
- **WHEN** an owner turned access off and a member sends `notifyClub` naming the club with `join`
- **THEN** the AppView doesn't ask the club's host to join, so an open club doesn't admit it again

### Requirement: Admins act as the club through a group session
Writes made as the club, such as roles, memberships, rules, `about`, `config` and the club profile, SHALL use a session for the club's account. They SHALL NOT use the admin's own session or the AppView. The creator SHALL get that session at creation. Any other owner, admin or moderator SHALL get it by signing in to the club's account through its host, which checks their roles. The app SHALL ask the host for each kind of record the club writes apart from the others and from creating or changing the space, since the host drops a scope whole when the member's roles don't cover all of it: signing in SHALL give each of them every write their role has. When the athlete closes the sign-in browser, or comes back to the app from it without having finished, the page SHALL stop waiting and offer signing in again, with no error. A browser left open behind the app SHALL still be able to finish the sign-in.

#### Scenario: Second admin
- **WHEN** Bob is made admin of Alice's club and opens Manage club
- **THEN** he signs in to the club's account through its host and can then edit the club: its name and profile, its goals, events, pins and trail updates

#### Scenario: Moderator hides a reported thread
- **WHEN** a moderator signs in to the club's account and hides a reported thread
- **THEN** the host accepts the club's label in the discussion space, and still refuses them a pin there

#### Scenario: Closing the browser
- **WHEN** Bob taps Sign in as the club on a phone or on desktop and closes the browser before signing in
- **THEN** the page stops waiting for the browser, shows no error, and he can tap Sign in as the club again

#### Scenario: Finishing after coming back
- **WHEN** Bob comes back to the desktop app with the browser still open, then returns to the browser and signs in
- **THEN** he is signed in as the club without starting again

### Requirement: Group sessions are dropped when they stop working
The app SHALL keep each club's session in secure storage, tied to the signed-in account. It SHALL drop the session on sign-out and when the host refuses it.

#### Scenario: Role removed
- **WHEN** Bob's admin role is removed and he next tries to edit the club
- **THEN** the host refuses the session, the app drops it, and Manage club is no longer offered

### Requirement: Clubs are created with a discussion space
Creating a club SHALL also create its `app.activitytracker.space.clubDiscussion` space with the policy clubs/club-discussions gives it, as part of the same create, so a failed create is retried as `A failed create is retried, never duplicated` says.

#### Scenario: Created with discussions
- **WHEN** Alice creates a club
- **THEN** the club has a discussion space its members may write to, and its Discussions tab shows "No threads yet" rather than "Turn on discussions"

#### Scenario: Discussion space fails
- **WHEN** provisioning succeeds but creating the discussion space fails
- **THEN** the app reports the failure, and retrying finishes the same club with its discussion space

### Requirement: Clubs are created with an events space
Creating a club SHALL also create its events space, a `community.lexicon.calendar.collection` space with the policy clubs/club-events gives it, as part of the same create. A failed create SHALL be retried as `A failed create is retried, never duplicated` says. The club's group session SHALL be able to create that space and to write events, event details and labels in it, for owners, admins and moderators.

#### Scenario: Created with events
- **WHEN** Alice creates a club
- **THEN** the club has an events space of the community calendar type, and its Events tab shows "No upcoming events" rather than "Turn on events"

#### Scenario: Events space fails
- **WHEN** provisioning succeeds but creating the events space fails
- **THEN** the app reports the failure, and retrying finishes the same club with its events space

#### Scenario: Moderator signs in as the club
- **WHEN** a moderator signs in to the club's account to create an event
- **THEN** the session lets them write events and event details in the events space
