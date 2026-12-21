## MODIFIED Requirements

### Requirement: One notice at a time, in the promises' place
The login screen SHALL show at most one notice, in the promises' place: having left Activity Tracker first, then Sign in again, then an expired session, then a shared link waiting for sign-in. Showing or changing a notice, or showing suggestions in its place, SHALL NOT move the handle field or Sign in. A failed sign-in, and a typed handle found to have no account, SHALL show under the handle field, not as a notice.

#### Scenario: Expired and Sign in again
- **WHEN** the login screen has both an expiry and a chosen Sign in again to report
- **THEN** it shows the Sign in again notice only

#### Scenario: A failure with a notice
- **WHEN** alice's session expired and her sign-in then fails to start
- **THEN** the expired notice stays, and the failure shows under the handle field

#### Scenario: Expired with a waiting link
- **WHEN** alice's session expired and she then opens a link to an activity
- **THEN** the expired notice shows, and the activity opens once she has signed in
