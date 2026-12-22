# profile/ai-preference Specification

## Purpose
Lets an athlete declare, publicly with `community.lexicon.preference.ai`, whether AI may use the public data they write in this app, scoped to the app's own collections, and makes the AppView honour it.

## Requirements

### Requirement: AI use is a settings page with three choices
Settings SHALL have an "AI use" row, summarised as Allowed, Not allowed, Mixed or No preference, opening a page with three described choices (Allow, Don't allow, No preference) that set all four uses at once, and an Advanced strip setting training, inference, synthetic content and embeddings separately, each Allow or Don't allow. The summary SHALL be left out until read.

#### Scenario: Choosing Don't allow
- **WHEN** alice chooses Don't allow
- **THEN** all four uses read Don't allow, and the row says Not allowed

#### Scenario: Mixed
- **WHEN** alice allows inference and denies the other three under Advanced
- **THEN** no choice is marked, and the row says Mixed

### Requirement: The setting writes collection-scoped records only
A choice SHALL write one `community.lexicon.preference.ai` record per public collection athletes write in the app (activities, posts, comments, segments, trail and site reports, routes, gear items, goals), each scoped to that collection, through the outbox. No preference SHALL delete them. The app SHALL never write, change or delete the account-wide `self` record.

#### Scenario: Allowing
- **WHEN** alice chooses Allow
- **THEN** her repo gains an AI preference record for each listed collection with all four uses allowed, and no `self` record

#### Scenario: No preference
- **WHEN** alice then chooses No preference
- **THEN** those records are deleted

### Requirement: Other apps' preferences are shown, not overwritten
An account-wide `self` record SHALL be shown on the page as a notice ("Set for your whole account by another app") with its uses, read-only. A collection record the app didn't write SHALL be shown as the current value and replaced only when the athlete changes the setting.

#### Scenario: Set by another app
- **WHEN** alice's repo has a `self` AI preference denying training
- **THEN** the page shows the notice with that use, and her choices here still apply to the app's collections

### Requirement: The AppView keeps the effective preference
The AppView SHALL index `community.lexicon.preference.ai` records of athletes it serves, from repos only, and answer, per athlete, collection and use, the effective preference: the collection record's value, else the `self` record's, else none. Any AI feature SHALL skip an athlete whose effective preference denies its use. Records SHALL be dropped with their deletion and the account.

#### Scenario: Collection beats self
- **WHEN** alice's `self` allows embeddings and her `feed.activity` record denies them
- **THEN** her effective preference for embeddings on activities is deny

#### Scenario: No records
- **WHEN** bob has written none
- **THEN** his effective preference is none for every use

### Requirement: The AI use page is native on iOS
The iOS app SHALL draw the AI use page natively, with the same choices, Advanced strip and notice.

#### Scenario: On iPhone
- **WHEN** alice opens AI use on an iPhone
- **THEN** a native settings page shows the three choices and Advanced
