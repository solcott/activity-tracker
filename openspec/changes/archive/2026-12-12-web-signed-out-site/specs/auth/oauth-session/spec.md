## MODIFIED Requirements

### Requirement: One notice at a time, in the promises' place
The login screen SHALL show at most one notice, in the promises' place: having left Activity Tracker first, then Sign in again, then an expired session, then a shared link waiting for sign-in. Showing or changing a notice SHALL NOT move the handle field or Sign in. A failed sign-in SHALL show under the handle field, not as a notice.

#### Scenario: Expired and Sign in again
- **WHEN** the login screen has both an expiry and a chosen Sign in again to report
- **THEN** it shows the Sign in again notice only

#### Scenario: A failure with a notice
- **WHEN** alice's session expired and her sign-in then fails to start
- **THEN** the expired notice stays, and the failure shows under the handle field

#### Scenario: Expired with a waiting link
- **WHEN** alice's session expired and she then opens a link to an activity
- **THEN** the expired notice shows, and the activity opens once she has signed in

## ADDED Requirements

### Requirement: A waiting link is named on the login screen
While a link waits for sign-in (`ui/deep-links`) and no other notice shows, the login screen SHALL show a notice in the promises' place naming what kind of page was shared (an activity, a profile, a club, a place, a post, or a page), saying it opens once they've signed in and that what they can see depends on who it's shared with.

#### Scenario: Shared activity
- **WHEN** someone signed out opens a link to an activity
- **THEN** the login screen shows "Someone shared an activity with you" in the promises' place

#### Scenario: Shared club
- **WHEN** someone signed out opens a link to a club
- **THEN** the notice names a club

#### Scenario: Link opened
- **WHEN** they sign in
- **THEN** the shared page opens and the notice is gone

### Requirement: The app's own links show no notice
A link the app opens by itself, such as a recording's notification or the Account page, SHALL show no shared-link notice while it waits for sign-in.

#### Scenario: Recording notification
- **WHEN** a signed-out athlete taps a recording's notification
- **THEN** the login screen shows no shared-link notice

### Requirement: On the web the sky names what's waiting
On the web's front page (`ui/web-shell`), while the shared-link notice shows, the sky's heading SHALL read "Sign in to see this" followed by the page's kind.

#### Scenario: Web heading
- **WHEN** someone signed out opens a link to an activity on the web
- **THEN** the sky reads "Sign in to see this activity"

### Requirement: On the web the promises sit beside the form
On the web's front page the promises, or the notice in their place, SHALL sit beside the handle field, Sign in and Create an account from 840dp wide, and above them narrower.

#### Scenario: Web front page
- **WHEN** someone opens the web app signed out in a 1440dp-wide window with no notice
- **THEN** the three promises sit beside the handle field, Sign in and Create an account
