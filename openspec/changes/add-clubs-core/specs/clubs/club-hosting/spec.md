# clubs/club-hosting Specification

## Purpose

Defines where clubs live and who may act for them: the app's own Atmosphere Groups host, how a club is provisioned, the roles every club the app creates starts with, the AppView's read-only `app` role, and the group sessions admins use to act as the club.

## ADDED Requirements

### Requirement: The app runs its own group host
The deployment SHALL run a pinned version of the Atmosphere Groups reference host beside the AppView, with the app's OAuth client allowed to provision groups on it. The local docker stack SHALL run the same pinned host, so creating and joining a club works end to end locally.

#### Scenario: Local stack
- **WHEN** the local stack is up and a signed-in athlete creates a club
- **THEN** the club is a group account on the local group host, and the app shows its page

### Requirement: Creating a club provisions a group in one step
Creating a club SHALL provision a group account on the app's group host for the creator, and SHALL write the club's `org.atgrp.about`, `org.atgrp.config` and `app.activitytracker.club.profile` in its `meta` space. It SHALL make the creator a member holding the `admin` role. If any step fails, the app SHALL report the failure and SHALL NOT show the club as created. Retrying SHALL complete the same club rather than provision a second one.

#### Scenario: Created
- **WHEN** Alice creates "Lone Peak Riders" with sport Ride and the Approve requests policy
- **THEN** a group account exists with that about, `joinPolicy: approval` and sport Ride, and Alice is its admin

#### Scenario: Profile write fails
- **WHEN** provisioning succeeds but writing the club's profile fails
- **THEN** the app reports the failure, and retrying finishes the same club

### Requirement: Clubs start with fixed roles
Every club the app creates SHALL have these roles:
- `admin`: may manage everything and assign every role.
- `moderator`: may manage memberships and assign only `member`.
- `member`: the default role for members admitted by joining.
- `app`: grants read on the club's `meta` and `members` spaces and nothing else.

The app SHALL let a member assign only the roles their own roles' `canAssign` allows. It SHALL NOT let the last admin give up `admin` or leave.

#### Scenario: Moderator promotes
- **WHEN** a moderator tries to make a member an admin
- **THEN** the app doesn't offer it, and the host would refuse it

#### Scenario: Last admin
- **WHEN** a club's only admin tries to leave
- **THEN** the app asks them to make someone else admin first

### Requirement: The AppView reads clubs through the `app` role
At creation, the club SHALL grant the AppView's service DID a membership holding only the `app` role. The AppView SHALL NOT count as a member: it SHALL be left out of member counts, member lists and every member-facing view. An admin SHALL be able to turn this access off and on again as "Show this club in Activity Tracker". The app SHALL warn, before the admin turns it off, that the club's members and private details will stop showing in the app.

#### Scenario: Member count
- **WHEN** a club has its creator and the AppView's `app` membership
- **THEN** its member count is 1

#### Scenario: Access turned off
- **WHEN** an admin turns off "Show this club in Activity Tracker"
- **THEN** the AppView's membership is deleted, and after its last sync expires the club shows as limited or unavailable

### Requirement: Admins act as the club through a group session
Writes made as the club, such as roles, memberships, rules, `about`, `config` and the club profile, SHALL use a session for the club's account. They SHALL NOT use the admin's own session or the AppView. The creator SHALL get that session at creation. Any other admin or moderator SHALL get it by signing in to the club's account through its host, which checks their roles.

#### Scenario: Second admin
- **WHEN** Bob is made admin of Alice's club and opens Manage club
- **THEN** he signs in to the club's account through its host and can then edit the club

### Requirement: Group sessions are dropped when they stop working
The app SHALL keep each club's session in secure storage, tied to the signed-in account. It SHALL drop the session on sign-out and when the host refuses it.

#### Scenario: Role removed
- **WHEN** Bob's admin role is removed and he next tries to edit the club
- **THEN** the host refuses the session, the app drops it, and Manage club is no longer offered
