# Spec Delta

## MODIFIED Requirements

### Requirement: The native sign-in screen says what the shared one says
The native sign-in screen SHALL show the same promises, notices and messages, in the same words and the same places, as the shared sign-in screen for the same state: the promises, or the one notice for having left Activity Tracker, a chosen Sign in again, or an expired session with a recording still running behind it; a failed sign-in with its reason under the handle field; and Create an account.

#### Scenario: Server unreachable
- **WHEN** sign-in can't start because the server can't be reached
- **THEN** the screen shows "Couldn't start sign-in. Couldn't reach the server." under the handle field

#### Scenario: Expired session
- **WHEN** the last session ended because it expired
- **THEN** the screen shows the expired notice in place of the promises, and the handle is filled in

#### Scenario: After leaving
- **WHEN** `alice.test` has just left Activity Tracker
- **THEN** the screen shows the notice that she left and that her atproto account `alice.test` is unchanged, with the handle field empty
