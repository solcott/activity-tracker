# auth/oauth-session Specification

## Purpose

Defines how the client keeps an athlete's OAuth session: when refreshing its tokens ends it and when it doesn't, how refreshing, signing in and signing out are kept from overwriting each other, what ending an expired session clears, how a rejected access token is refreshed, and what the athlete is told when their session expired.

## Requirements

### Requirement: Only a dead session is ended by a refresh
A token refresh SHALL end the session only when the authorization server refuses the grant (`invalid_grant`, `invalid_client` or `unauthorized_client`), when the session has no refresh token, or when the refresh returns a different account.

#### Scenario: Refresh token revoked
- **WHEN** a refresh is answered with `invalid_grant`
- **THEN** the session ends

#### Scenario: Refresh returns another account
- **WHEN** a refresh succeeds but names a different account than the session's
- **THEN** the session ends

### Requirement: Any other refresh failure keeps the session
A refresh that fails for any other reason SHALL keep the session, so that a later request refreshes again. The request that needed the refresh SHALL fail, reported as a problem on the server for a server error and as the server being unreachable when no response came from the authorization server.

#### Scenario: Authorization server unavailable
- **WHEN** a refresh gets a `503` from the authorization server
- **THEN** the athlete stays signed in, the request fails saying the server had a problem, and the next request tries the refresh again

#### Scenario: Rate limited
- **WHEN** a refresh gets a `429`
- **THEN** the athlete stays signed in and the request fails

#### Scenario: Offline
- **WHEN** a refresh can't reach the authorization server
- **THEN** the athlete stays signed in and the request fails saying the server couldn't be reached

### Requirement: Refreshing, signing in and signing out don't overwrite each other
Signing out, completing a sign-in and refreshing SHALL each finish before the next starts. A refresh SHALL never save a session after a sign-out, and signing out SHALL revoke the newest refresh token the session holds.

#### Scenario: Sign out during a refresh
- **WHEN** the athlete signs out while a refresh is waiting for the authorization server, and the refresh then succeeds
- **THEN** the athlete stays signed out, the refreshed tokens are not saved, and the refresh token that was revoked is the newest one

#### Scenario: Sign-in completes during a refresh
- **WHEN** a sign-in completes while an earlier session's refresh is running
- **THEN** the signed-in session is the new one

### Requirement: An expired session is cleared like a sign-out
When a refresh ends the session, the app SHALL clear what a sign-out clears: the stored session, the cached feed and the cached responses. It SHALL NOT try to revoke the dead token. Requests made after the session ended SHALL fail without trying the refresh again.

#### Scenario: Expiry clears the cached feed
- **WHEN** an athlete's refresh is answered with `invalid_grant`
- **THEN** the app shows the login screen, and the feed cached for that session, including other athletes' Followers and Mutuals activities, is gone

#### Scenario: Requests in flight when the session expires
- **WHEN** several requests need a refresh at once and the refresh is answered with `invalid_grant`
- **THEN** the authorization server is asked once, and every request fails

### Requirement: A rejected access token is refreshed once
When the athlete's PDS rejects an access token as invalid, the app SHALL refresh and retry only if that token is still the session's current one. A request whose token was already replaced SHALL retry with the current token without refreshing again.

#### Scenario: Concurrent requests with a rejected token
- **WHEN** two requests sent with the same access token are both rejected as `invalid_token`
- **THEN** the app refreshes once and both retry with the new token

#### Scenario: Retry never reuses the rejected token
- **WHEN** a request's token is rejected after another request already refreshed
- **THEN** the request retries with the refreshed token, not the rejected one, and no further refresh is made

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

### Requirement: The authorization response's issuer is checked
When an OAuth redirect returns, the client SHALL refuse it if it carries an `iss` other than the issuer sign-in started with. It SHALL also refuse a redirect with no `iss` when that authorization server's metadata advertised `authorization_response_iss_parameter_supported: true`. A server that didn't advertise it MAY omit `iss`.

#### Scenario: Matching issuer
- **WHEN** the redirect's `iss` equals the issuer sign-in started with
- **THEN** the client exchanges the code and signs in

#### Scenario: Other issuer
- **WHEN** the redirect's `iss` names a different authorization server
- **THEN** sign-in fails without exchanging the code

#### Scenario: Missing issuer from a server that advertises it
- **WHEN** the authorization server advertised `authorization_response_iss_parameter_supported: true` and the redirect has no `iss`
- **THEN** sign-in fails without exchanging the code

#### Scenario: Missing issuer from a server that doesn't advertise it
- **WHEN** the authorization server's metadata doesn't advertise the parameter and the redirect has no `iss`
- **THEN** the client exchanges the code and signs in

#### Scenario: Sign-in started by an older build
- **WHEN** a sign-in started before the client recorded whether the server advertises `iss` returns without one
- **THEN** the client treats it as not advertised and exchanges the code

### Requirement: The login screen states the app's promises
With no notice to show, the login screen SHALL show, above the handle field, three numbered promises: that the athlete's activities live in their own ATProto account; that they choose who sees each part, where their server supports it; and that they can leave at any time, keeping their account and its other apps. The handle field, any failure, Sign in and Create an account SHALL sit at the bottom of the screen, above the keyboard.

#### Scenario: First open
- **WHEN** someone opens the app signed out with no notice
- **THEN** the login screen shows the three promises, then the handle field, Sign in and Create an account at the bottom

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

### Requirement: Sign-in asks for the permission sets
Where the deployment uses permission sets, every client's sign-in SHALL ask for `atproto`, the app's athlete set, the Atmosphere Groups participation set, and the separate scopes the sets can't hold, and nothing else. The hosted client metadata SHALL declare every scope any of the app's sign-ins asks for, the club's included.

#### Scenario: New sign-in
- **WHEN** an athlete signs in on a deployment that uses permission sets
- **THEN** the authorization request includes the athlete set and no `transition:` scope

#### Scenario: Client metadata
- **WHEN** a PDS fetches the hosted client metadata
- **THEN** its `scope` lists the athlete set and the club set, and no `transition:` scope

### Requirement: A session granted the old scope keeps working
A session granted `transition:generic` SHALL keep working with no prompt, counted as covering what the athlete set and the blob and `space.for-my.activity` scopes cover. It SHALL still lack any space grant the new scope adds, as it does today.

#### Scenario: Existing session after the update
- **WHEN** alice, signed in before the update with `transition:generic`, opens the app afterwards
- **THEN** she stays signed in, her queued saves upload, and nothing asks her to sign in again

### Requirement: A missing scope points to signing in again
When the PDS refuses a call for a scope the session lacks, the app SHALL NOT end the session. A page whose action was refused SHALL show its sign-in-again notice naming the feature, with Sign in again. A queued save refused that way SHALL be held, not discarded, listed with the other refused uploads with Sign in again in place of Retry, and sent on its own after the athlete signs in again.

#### Scenario: Refused action on a page
- **WHEN** bob's session lacks a scope and he likes a Followers activity
- **THEN** the page shows the sign-in-again notice for likes, and bob stays signed in

#### Scenario: Refused queued save
- **WHEN** the outbox's write of bob's activity is refused for a missing scope
- **THEN** the activity stays on his device, the refused uploads list shows it with Sign in again, and it uploads on its own after he signs in again
