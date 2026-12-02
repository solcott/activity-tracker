# Spec Delta

## ADDED Requirements

### Requirement: The Account page is cards of rows
The Account page SHALL show, in cards of rows:
- the account (avatar, display name, handle; the DID with Copy; the server);
- the sign-in's state, with Sign in again when it needs renewing;
- password and security, as one line naming the PDS host with More opening the full explanation;
- the data export, as a row with one line and More;
- Sign out;
- a row opening Leave Activity Tracker.

#### Scenario: Where to change the password
- **WHEN** alice reads Password and security on the Account page
- **THEN** one line says these are managed by `pds.example.com`, and More adds that Activity Tracker never sees her password

#### Scenario: Sign-in needs renewing
- **WHEN** alice's sign-in needs renewing
- **THEN** the sign-in row says so and offers Sign in again
