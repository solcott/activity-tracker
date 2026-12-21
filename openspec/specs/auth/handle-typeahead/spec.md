# auth/handle-typeahead Specification

## Purpose

Help people find their handle at sign-in: the accounts used on this device, matches from the app's AppView, and, only once chosen, Bluesky's public search; and say a typed handle has no account before Sign in is tapped.

## Requirements

### Requirement: The device remembers the accounts signed in on it
Every completed sign-in SHALL remember the account on this device: its DID, handle, display name and avatar, and when it last signed in. Signing in again SHALL refresh them. The list SHALL be kept on the device only, never written to a repo or sent to the AppView, and SHALL survive restarts. Leaving Activity Tracker SHALL remove the account from it.

#### Scenario: Remembered after sign-in
- **WHEN** alice signs in as `alice.test` on her phone and later signs out
- **THEN** the login screen's list on that phone offers `alice.test` with her name and avatar

#### Scenario: Refreshed
- **WHEN** alice changes her handle to `alice.example.com` and signs in again on that phone
- **THEN** the list shows `alice.example.com` once, not both handles

#### Scenario: Leaving
- **WHEN** alice leaves Activity Tracker on that phone
- **THEN** `alice.test` is no longer in its list

### Requirement: An account can be forgotten
The athlete SHALL be able to remove a remembered account from this device's list from the list itself, without signing in. Removing it SHALL take nothing else from the device: the account's queued writes, if any, stay.

#### Scenario: Forget from the list
- **WHEN** someone on alice's phone focuses the handle field and chooses Forget on `bob.test`'s row
- **THEN** `bob.test` is gone from the list, and the rest stay

### Requirement: Suggestions take the promises' place
While the handle field has focus on a phone (Android or iOS), suggestions SHALL show in the promises' place, directly above the field, the way a notice does; the handle field, Sign in and Create an account SHALL NOT move. On desktop and web the suggestions SHALL open as a list under the field that arrow keys move through, Enter picks from and Escape closes. When the field loses focus the promises, or the notice, SHALL return.

#### Scenario: Phone
- **WHEN** alice taps the handle field on her phone with no notice showing
- **THEN** the suggestions replace the promises above the field, and the field and Sign in stay where they were

#### Scenario: Desktop keyboard
- **WHEN** alice types `ali` on desktop, presses Down twice and Enter
- **THEN** the second suggestion is picked

### Requirement: An empty field suggests this device's accounts
With the field empty, the suggestions SHALL list this device's remembered accounts, most recently signed in first, under "On this device". Each suggestion SHALL show the avatar, the display name and the handle, never a DID.

#### Scenario: Most recent first
- **WHEN** a phone remembers `alice.test` (signed in yesterday) and `bob.test` (last week), and the field is empty
- **THEN** the suggestions list Alice, then Bob, under "On this device"

### Requirement: Typing suggests matches in groups
From two characters typed, the suggestions SHALL list the remembered accounts whose handle or name matches, then the AppView's matches, then, while Bluesky search is on, Bluesky's matches under a heading saying they don't use Activity Tracker yet. An account SHALL appear once, in the first group it belongs to. When a notice filled the field (an expiry, Sign in again), suggestions SHALL show only once the athlete edits the handle.

#### Scenario: No duplicates
- **WHEN** Bluesky search is on and `al` matches `alice.test` on this device, on the AppView and on Bluesky
- **THEN** `alice.test` shows once, under "On this device"

#### Scenario: After an expiry
- **WHEN** alice's session expired and the login screen opens with `alice.test` filled in
- **THEN** the expired notice shows and no suggestions do until she changes the handle

### Requirement: Picking a suggestion signs in
Picking a suggestion SHALL fill the field with its handle and start sign-in at once, as Sign in does.

#### Scenario: Pick
- **WHEN** alice picks `alice.test` from the suggestions
- **THEN** the field reads `alice.test` and her browser opens to sign in

### Requirement: The AppView suggests accounts to someone signed out
The AppView SHALL answer a typeahead query without a viewer: up to 8 accounts whose handle or display name matches what was typed (at least 2 characters, at most 64), exact handle first, then handle prefix, then name prefix. It SHALL return only accounts it serves to a viewer who isn't signed in (`profile/signed-out-visibility`), and for each only the DID, handle, display name and avatar. It SHALL fall under the limit for queries without service auth (`dev/rate-limits`).

#### Scenario: Matches
- **WHEN** someone signed out asks for `ali`
- **THEN** `alice.test` (Alice Rivera) is returned with her handle, name and avatar and nothing else

#### Scenario: Opted out
- **WHEN** dan has turned off Show to people who aren't signed in, and someone asks for `dan`
- **THEN** dan is not returned

#### Scenario: Too short
- **WHEN** someone asks for `a`
- **THEN** the AppView refuses the query as invalid

### Requirement: Nothing goes to Bluesky until chosen
Bluesky search SHALL be off by default, and nothing typed SHALL be sent to Bluesky until the athlete chooses to search Bluesky on this device. From two characters typed, the suggestions SHALL end with "Can't find your account? Search all Bluesky accounts". Choosing it SHALL show, in place, that what's typed will be sent to Bluesky's public search, with Search Bluesky and Not now.

#### Scenario: Off by default
- **WHEN** someone types `carol` on a new device
- **THEN** nothing is sent to Bluesky, and the suggestions end with the offer to search Bluesky

### Requirement: Bluesky search is a device choice
Search Bluesky SHALL turn the search on for this device, remembered without signing in, and the offer's row SHALL then offer to turn it off. While on, the app SHALL send what's typed to Bluesky's public typeahead directly and list what it returns.

#### Scenario: Turning it on
- **WHEN** they choose the offer and then Search Bluesky
- **THEN** Bluesky's matches for `carol` show after the app's, and the next sign-in on that device searches Bluesky too

#### Scenario: Not now
- **WHEN** they choose the offer and then Not now
- **THEN** nothing is sent to Bluesky, and the offer row shows again

#### Scenario: Turning it off
- **WHEN** Bluesky search is on and they choose Turn off in the suggestions
- **THEN** nothing more is sent to Bluesky from this device

### Requirement: Suggestions never block sign-in
Any handle or DID SHALL still be typed and signed in with, matched or not. When the AppView or Bluesky can't be reached or refuses (a rate limit), the suggestions SHALL keep what they have, or say in one line that suggestions aren't available right now, and Sign in SHALL work as before.

#### Scenario: AppView unreachable
- **WHEN** the AppView doesn't answer while alice types `alice.test`
- **THEN** one line says suggestions aren't available right now, and Sign in signs her in

#### Scenario: A first-time athlete
- **WHEN** erin, who has never used the app, types `erin.example.com`
- **THEN** no suggestion matches, and Sign in signs her in

### Requirement: Loading and no matches
Earlier results SHALL stay while new ones load, and a loading row SHALL show only when nothing has come back after a moment. With no match anywhere, the suggestions SHALL say so and still offer Bluesky search when it is off.

#### Scenario: Still loading
- **WHEN** alice types `alic` after `ali` returned Alice
- **THEN** Alice stays listed until the new answer replaces it

#### Scenario: No matches
- **WHEN** someone types `zzq` with Bluesky search off and nothing matches
- **THEN** the suggestions say no accounts match and offer to search Bluesky

### Requirement: A typed handle is checked when typing pauses
When typing pauses on text that looks like a full handle (it holds a dot and no spaces) and wasn't picked from the suggestions, the app SHALL resolve it. If the handle doesn't exist, "No account found for that handle" SHALL show under the field, where a failed sign-in shows, and go when the text changes. A check that is still running or that succeeds SHALL show nothing, a check that fails for another reason (offline) SHALL show nothing, and Sign in SHALL stay available in every case.

#### Scenario: A typo
- **WHEN** alice types `alcie.test` and pauses
- **THEN** "No account found for that handle" shows under the field before she taps Sign in

#### Scenario: Offline
- **WHEN** alice types `alice.test` and pauses with no connection
- **THEN** nothing shows under the field, and Sign in stays available
