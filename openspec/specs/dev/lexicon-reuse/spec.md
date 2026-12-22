# dev/lexicon-reuse Specification

## Purpose
Records, for every record type the app defines, whether it reuses, extends or keeps its own lexicon beside the community and Bluesky ones, and why, so the choice is made once and can be checked.

## Requirements

### Requirement: Every record lexicon says why it is ours
Every `app.activitytracker` lexicon of type `record` SHALL end its main description with a reuse note: "Reuse:" followed by adopt, extend or keep ours, the community or Bluesky lexicon it was weighed against (or that none exists), and the reason in one sentence. A test SHALL fail for a record lexicon without one.

#### Scenario: A new record type
- **WHEN** a change adds a record lexicon whose description has no "Reuse:" note
- **THEN** the lexicon reuse test fails, naming the lexicon

#### Scenario: Likes
- **WHEN** a developer reads `feed.like`'s description
- **THEN** it says the app keeps its own because likes on non-public activities live in tier spaces, which `community.lexicon.interaction.like` and `app.bsky.feed.like` records can't

### Requirement: The decisions are listed in one place
`lexicons/README.md` SHALL list each decision: the record, the outcome, the lexicon weighed and the reason, plus the community lexicons recorded to revisit (`rating.*` for trail ratings, `interaction.reaction`, `story`, `meta.links` once the app has links) and the decision to build sharing a Public activity to Bluesky as its own change.

#### Scenario: Checking a decision
- **WHEN** a developer asks why sites don't use `community.lexicon.location.place`
- **THEN** the README's table gives the outcome (extend with `location.geo`) and the reason

### Requirement: Single-app lexicons aren't followed
The decisions SHALL name the other fitness lexicons that are one app's own (`fit.jogga`, `social.pace`, `world.treeline`, `app.attrails`, `app.fitsky`) as not followed, since following one app's lexicon is not reuse.

#### Scenario: Gear
- **WHEN** a developer reads `gear.item`'s reuse note
- **THEN** it names `world.treeline.gear.item` as one app's lexicon the app doesn't follow
