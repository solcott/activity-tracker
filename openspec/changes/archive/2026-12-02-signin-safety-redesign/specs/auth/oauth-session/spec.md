# Spec Delta

## MODIFIED Requirements

### Requirement: The login screen says the session expired
After a session ends because its refresh was refused, the login screen SHALL show a notice in place of the promises that the session expired and that signing in again continues, and SHALL fill in that account's handle. While a recording is running, the notice SHALL also say the recording is still going. After a sign-out the athlete chose, the login screen SHALL show the promises, no notice and an empty handle field.

#### Scenario: Expired without a recording
- **WHEN** alice's session expires
- **THEN** the login screen shows the expired notice in place of the promises, with `alice.test` filled in

#### Scenario: Expired during a recording
- **WHEN** alice's session expires 20 minutes into a run
- **THEN** the expired notice also says her recording is still running

#### Scenario: Chosen sign-out
- **WHEN** alice signs out from the Account page
- **THEN** the login screen shows the promises, no notice and an empty handle field

### Requirement: The login screen after Sign in again
After the athlete chose Sign in again on the Account page, the login screen SHALL fill in that account's handle and show a notice in place of the promises that signing in again updates the app's permissions, with no expiry notice.

#### Scenario: Chosen sign in again
- **WHEN** bob chooses Sign in again on the Account page
- **THEN** the login screen shows `bob.test` filled in and the Sign in again notice, with no expiry notice

#### Scenario: Sign in again then cancelled
- **WHEN** bob chooses Sign in again, starts signing in and cancels in the browser
- **THEN** the login screen still shows `bob.test` filled in

## ADDED Requirements

### Requirement: The login screen states the app's promises
With no notice to show, the login screen SHALL show, above the handle field, three numbered promises: that the athlete's activities live in their own ATProto account; that they choose who sees each part, where their server supports it; and that they can leave at any time, keeping their account and its other apps. The handle field, any failure, Sign in and Create an account SHALL sit at the bottom of the screen, above the keyboard.

#### Scenario: First open
- **WHEN** someone opens the app signed out with no notice
- **THEN** the login screen shows the three promises, then the handle field, Sign in and Create an account at the bottom

### Requirement: One notice at a time, in the promises' place
The login screen SHALL show at most one notice, in the promises' place: having left Activity Tracker first, then Sign in again, then an expired session. Showing or changing a notice SHALL NOT move the handle field or Sign in. A failed sign-in SHALL show under the handle field, not as a notice.

#### Scenario: Expired and Sign in again
- **WHEN** the login screen has both an expiry and a chosen Sign in again to report
- **THEN** it shows the Sign in again notice only

#### Scenario: A failure with a notice
- **WHEN** alice's session expired and her sign-in then fails to start
- **THEN** the expired notice stays, and the failure shows under the handle field
