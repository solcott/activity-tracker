## MODIFIED Requirements

### Requirement: The Account page identifies the account
The Account page SHALL show the signed-in account's handle and the host name of the PDS it is hosted on. Its DID SHALL be under a folded "Technical details" strip, closed when the page opens, as "Account ID (DID)" with Copy. The handle SHALL be shown as the session knows it, without a network read.

#### Scenario: Account details
- **WHEN** alice, signed in as `alice.test` on the PDS at `https://pds.example.com`, opens the Account page
- **THEN** it shows `alice.test` and `pds.example.com`, and a closed Technical details strip

#### Scenario: Opening Technical details
- **WHEN** alice opens Technical details
- **THEN** it shows "Account ID (DID)" over her `did:plc:` DID, with Copy

#### Scenario: Copying the DID
- **WHEN** alice chooses to copy her DID
- **THEN** her DID is on the clipboard and the page confirms it with "Account ID copied"

### Requirement: The Account page is cards of rows
The Account page SHALL show, in cards of rows:
- the account (avatar, display name, handle; the server; Technical details, folded, with the DID and Copy);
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
