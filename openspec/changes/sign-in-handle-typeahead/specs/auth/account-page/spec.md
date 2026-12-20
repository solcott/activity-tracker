## MODIFIED Requirements

### Requirement: Sign out lives on the Account page
The Account page SHALL offer Sign out. Signing out SHALL behave as a chosen sign-out does today: a recording in progress is kept for the account's next sign-in on this device, the login screen shows no expiry note and an empty handle, and queued writes stay on the device. Sign out SHALL keep the account in this device's list of remembered accounts (`auth/handle-typeahead`).

#### Scenario: Signing out with nothing pending
- **WHEN** alice, with nothing waiting to upload and no import saving, chooses Sign out
- **THEN** she is signed out at once without being asked, the login screen's handle field is empty, and focusing it offers `alice.test`

### Requirement: The Account page is cards of rows
The Account page SHALL show, in cards of rows:
- the account (avatar, display name, handle; the server; Technical details, folded, with the DID and Copy);
- the sign-in's state, with Sign in again when it needs renewing;
- password and security, as one line naming the PDS host with More opening the full explanation;
- the data export, as a row with one line and More;
- Sign out, then Sign out and forget this account;
- a row opening Leave Activity Tracker.

#### Scenario: Where to change the password
- **WHEN** alice reads Password and security on the Account page
- **THEN** one line says these are managed by `pds.example.com`, and More adds that Activity Tracker never sees her password

#### Scenario: Sign-in needs renewing
- **WHEN** alice's sign-in needs renewing
- **THEN** the sign-in row says so and offers Sign in again

#### Scenario: The sign-out rows
- **WHEN** alice opens the Account page
- **THEN** Sign out shows with Sign out and forget this account directly under it, before Leave Activity Tracker

## ADDED Requirements

### Requirement: Sign out and forget this account
Directly under Sign out, the Account page SHALL offer Sign out and forget this account. It SHALL sign out exactly as Sign out does, asking first when work is pending, and then remove the account from this device's list of remembered accounts.

#### Scenario: Signing out and forgetting
- **WHEN** alice, with nothing pending, chooses Sign out and forget this account
- **THEN** she is signed out at once, and focusing the login screen's handle field doesn't offer `alice.test`

#### Scenario: Forgetting with uploads waiting
- **WHEN** alice has 2 changes waiting and chooses Sign out and forget this account, then signs out anyway
- **THEN** she is no longer offered on this device, and the 2 changes still upload when she next signs in here as `alice.test`
