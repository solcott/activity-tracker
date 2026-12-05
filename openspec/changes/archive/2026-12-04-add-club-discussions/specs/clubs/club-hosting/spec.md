## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Clubs are created with a discussion space
Creating a club SHALL also create its `app.activitytracker.space.clubDiscussion` space with the policy clubs/club-discussions gives it, as part of the same create, so a failed create is retried as `A failed create is retried, never duplicated` says.

#### Scenario: Created with discussions
- **WHEN** Alice creates a club
- **THEN** the club has a discussion space its members may write to, and its Discussions tab shows "No threads yet" rather than "Turn on discussions"

#### Scenario: Discussion space fails
- **WHEN** provisioning succeeds but creating the discussion space fails
- **THEN** the app reports the failure, and retrying finishes the same club with its discussion space
