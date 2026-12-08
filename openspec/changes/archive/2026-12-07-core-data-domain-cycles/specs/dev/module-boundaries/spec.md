## ADDED Requirements

### Requirement: The data layer's domains depend on each other in one direction
The data layer's domains SHALL form layers, and a domain's code SHALL use only the domains in layers below its own. From the bottom, the layers SHALL be:
1. the base module;
2. the session's local feed state, the account, sign-in, moderation and recording;
3. activities;
4. the feed;
5. profiles;
6. every other domain;
7. the test-support graphs, which may use any domain.

A lower domain that must act when something happens in a higher one, or that must reach one, SHALL do it through a hook it declares and the higher domain contributes. The lower domain SHALL NOT name the higher one. A check in `./gradlew check` SHALL hold the layers in every source set of the data layer.

#### Scenario: A lower domain imports a higher one
- **WHEN** a file in a domain imports a declaration from another domain in its own layer or a higher one
- **THEN** `./gradlew check` fails and names the file and the import

#### Scenario: A new domain package
- **WHEN** the data layer gains a domain package that the layer check doesn't list
- **THEN** `./gradlew check` fails and names the package, so its layer is chosen rather than assumed

#### Scenario: Signing out after the change
- **WHEN** the athlete signs out, or their session ends
- **THEN** every domain's per-account data for that account is cleared as before: import saves, data exports, club sessions, recent searches and live segments

#### Scenario: Leaving with work pending
- **WHEN** the athlete signs out while uploads, an import save or a data export are still pending
- **THEN** the sign-out check reports the same pending work as before, and leaving cancels and clears the same jobs

#### Scenario: A club sign-in after the change
- **WHEN** a sign-in redirect returns for a club the athlete is signing in to
- **THEN** it completes the club's sign-in and leaves the account's own sign-in as it was

#### Scenario: Publishing an activity after the change
- **WHEN** the athlete publishes, edits, trims or deletes an activity with segment matching on
- **THEN** its segment track is written, replaced or deleted as before. The activity's club feed defaults, the upload queue's import-save rows, the recently used sports and the narrowing of training zones also behave as before.
