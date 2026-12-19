# Spec Delta

## ADDED Requirements

### Requirement: The AppView knows who has an inbox
The AppView SHALL record that an athlete has an `org.atgrp.inbox` only when that athlete announces their own inbox with service auth from its authority. An announcement naming any other athlete's inbox, or any other space type, SHALL be refused. Announcing SHALL be idempotent. The AppView SHALL NOT read, join or sync the inbox, and SHALL keep nothing of it but the fact and when it was last announced.

#### Scenario: Own inbox
- **WHEN** Bob's app announces `at:space/{Bob}/org.atgrp.inbox/self` with Bob's service auth
- **THEN** the AppView records that Bob has an inbox, and holds no record from it

#### Scenario: Someone else's inbox
- **WHEN** Alice's app announces Bob's inbox with Alice's service auth
- **THEN** the AppView refuses it, and records nothing for Bob

### Requirement: The inbox fact follows the account
The AppView SHALL drop an athlete's inbox fact when their account is deleted, and SHALL NOT tell it while the account is taken down, suspended or deactivated.

#### Scenario: Account deleted
- **WHEN** Bob deletes his account
- **THEN** the AppView no longer records that he has an inbox

#### Scenario: Account taken down
- **WHEN** Bob's account is taken down, and later made active again
- **THEN** no one is told he has an inbox while it's down, and club managers are told again once it's active

### Requirement: Only club managers learn who has an inbox
The AppView SHALL tell whether an athlete has an inbox only to a signed-in caller who is an owner, admin or moderator of the club they are inviting to, and only about athletes not in a block with that caller. Every other caller SHALL get no answer about it, with no difference between athletes who have an inbox and those who don't.

#### Scenario: A club moderator inviting
- **WHEN** a moderator of Alice's club lists athletes to invite to it
- **THEN** each athlete listed says whether they have an inbox

#### Scenario: A member who manages nothing
- **WHEN** a member with no role in the club asks the same query for that club
- **THEN** no athlete's inbox is told, for one who has an inbox or one who doesn't

#### Scenario: A blocked athlete
- **WHEN** an admin of Alice's club and Eve are in a block
- **THEN** the admin isn't told whether Eve has an inbox
