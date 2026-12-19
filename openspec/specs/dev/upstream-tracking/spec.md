# dev/upstream-tracking Specification

## Purpose
Keeps the app current with what it builds on but doesn't own: other projects' lexicons, the atproto services it runs against, and the atproto guides it follows. Every upstream thing has one pin, and a weekly watch reports when upstream moves past it.

## Requirements

### Requirement: Every upstream source has one pin in the manifest
One manifest, `lexicons/upstream.json`, SHALL name every upstream source: each lexicon repository, each atproto service image the local stack runs, and each atproto guide followed. Each entry SHALL state the source, its pin, its license, the files vendored from it and what the watch covers. No other file SHALL state a pin, except the stack's own image references.

#### Scenario: A vendored lexicon's pin
- **WHEN** someone asks which Atmosphere Groups spec commit `lexicons/org/atgrp/` was copied from
- **THEN** the manifest's entry for the spec names it, and no Kotlin comment or README states a commit

#### Scenario: A README keeps the license
- **WHEN** someone opens `lexicons/community/lexicon/README.md`
- **THEN** it holds Lexicon Community's license and points to the manifest for the pin

### Requirement: Image pins agree with the stack
`./gradlew check` SHALL fail, naming the service, when an image entry's digest in the manifest differs from the digest `docker/compose.yaml` runs for that service. It SHALL need no network access to check.

#### Scenario: Compose bumped alone
- **WHEN** someone changes the group host's digest in `docker/compose.yaml` and not in the manifest
- **THEN** `./gradlew check` fails and names `group-host`

### Requirement: A weekly watch compares every source with upstream
A GitHub Actions workflow SHALL run once a week and on demand, compare each manifest entry with its upstream, and report what moved past the pin. It SHALL need no repository secret, SHALL be allowed to read the repository and write issues and nothing else, and SHALL never push or open a pull request.

#### Scenario: The weekly run
- **WHEN** the week's scheduled run starts
- **THEN** it checks every entry in the manifest and changes no file in the repository

#### Scenario: Run on demand
- **WHEN** a maintainer starts the workflow by hand
- **THEN** it runs the same check as the scheduled run

### Requirement: The watch keeps one issue current
When the watch finds something to report, it SHALL open an issue labelled `upstream-watch`, or, when one is open, replace its body with the new report and comment with what is new since the last run. When it finds nothing, it SHALL close an open `upstream-watch` issue with a comment saying everything is current, and otherwise do nothing.

#### Scenario: First change
- **WHEN** a run finds a change and no `upstream-watch` issue is open
- **THEN** it opens one with the report

#### Scenario: Still behind next week
- **WHEN** the next run finds the same change and one more
- **THEN** it updates the open issue's body and comments naming the new change, and opens no second issue

#### Scenario: Caught up
- **WHEN** every source is at its pin or reviewed and an `upstream-watch` issue is open
- **THEN** the run closes it with a comment

#### Scenario: A quiet week
- **WHEN** a run finds nothing and no issue is open
- **THEN** it opens no issue and posts nothing

### Requirement: Changed lexicons are reported with how they changed
For each vendored lexicon that differs upstream from its pin, the report SHALL name the file, link the change and mark it breaking (something removed, made required, retyped, closed or tightened, or a changed record key), additive (a new def, optional field, union member or known value, or a loosened limit) or wording (descriptions only).

#### Scenario: A new optional field
- **WHEN** Lexicon Community's `calendar.event` gains an optional field after our pin
- **THEN** the report lists `calendar/event.json` as additive, linking the upstream commit

#### Scenario: A field becomes required
- **WHEN** an upstream lexicon we vendor makes an optional field required
- **THEN** the report lists it as breaking

#### Scenario: Only descriptions changed
- **WHEN** an upstream lexicon changes only its descriptions
- **THEN** the report lists it as wording

### Requirement: New upstream lexicons are reported
For a source whose watch covers new files, the report SHALL list each lexicon added upstream within the watched paths since the pin that the repository doesn't vendor, under its own heading, so it can be considered for reuse.

#### Scenario: A new community lexicon
- **WHEN** Lexicon Community adds `location.place` after our pin
- **THEN** the report lists `community.lexicon.location.place` as new and not used here

### Requirement: Open pull requests are reported for sources that watch them
For a source whose watch covers pull requests, the report SHALL list each open pull request with its title, author, link and, when its description states one, the date before which it won't merge, and SHALL mark those that touch a vendored file or a watched path. Lexicon Community, for-my.space and the Atmosphere Groups spec SHALL watch their pull requests; `bluesky-social/atproto` SHALL NOT.

#### Scenario: A proposed lexicon
- **WHEN** Lexicon Community has an open pull request adding `community.lexicon.rating.*`
- **THEN** the report lists it with its link and its merge date when stated

#### Scenario: A pull request on a file we vendor
- **WHEN** an open pull request changes `calendar/event.json`
- **THEN** the report marks it as touching a vendored file

### Requirement: Bluesky's lexicons are watched only where the app uses them
The watch over `bluesky-social/atproto` SHALL cover only the lexicon namespaces the app vendors from it, reporting changed and new lexicons there, and the releases of the atproto services the stack runs. It SHALL NOT report the repository's other lexicons or its pull requests.

#### Scenario: A change elsewhere in atproto
- **WHEN** `bluesky-social/atproto` changes an `app.bsky.feed` lexicon the app doesn't vendor
- **THEN** the report doesn't mention it

#### Scenario: A new space method
- **WHEN** a new lexicon appears under `com.atproto.space`
- **THEN** the report lists it as new and not used here

### Requirement: New service releases are reported
For each image entry, the report SHALL list releases published after the pinned one, newest first, each linking its release notes or changelog.

#### Scenario: A new group host
- **WHEN** the group host publishes a release after the one the stack pins
- **THEN** the report lists it with a link to its changelog

### Requirement: Changed guides are reported
For each guide entry, the report SHALL list a guide whose content changed since it was last reviewed, linking the page and, where the guide's source is in a repository, the change. Changes only to the site's navigation, header or footer SHALL NOT count. The repository SHALL NOT store a copy of a guide's text.

#### Scenario: The product guidelines are edited
- **WHEN** atproto.com's product guidelines page changes after the reviewed state
- **THEN** the report lists it with a link to the page and to the change

#### Scenario: Only the site menu changed
- **WHEN** the site's navigation changes on every page and no guide's content does
- **THEN** the report lists no guide

### Requirement: A reviewed change stops being reported
A manifest entry SHALL be able to record an upstream state a maintainer reviewed and chose not to take. The report SHALL list only what is newer than both the entry's pin and its reviewed state.

#### Scenario: Not taking a change
- **WHEN** a maintainer records a Lexicon Community commit as reviewed without bumping the pin
- **THEN** later runs don't report the changes up to that commit, and report later ones

### Requirement: A vendored copy that disagrees with its pin is reported first
When a vendored file differs from the same file upstream at the entry's pin, the report SHALL list it first, ahead of every other change, as a copy that doesn't match its pin.

#### Scenario: A pin moved without the files
- **WHEN** someone changes an entry's pin without copying the files at it
- **THEN** the next report's first item names each file that differs from the pinned upstream copy

### Requirement: One source failing doesn't stop the report
When a source can't be checked (its host is unreachable, answers an error, or its pull requests can't be read), the report SHALL list it under sources that couldn't be checked, with the reason, and SHALL still report every other source. A source that can't be checked SHALL NOT by itself make the run fail.

#### Scenario: Tangled is down
- **WHEN** Tangled doesn't answer during a run
- **THEN** the report lists the Tangled sources as not checked with the reason, and still reports `bluesky-social/atproto`, the images and the guides

### Requirement: The same check runs locally
`./gradlew checkUpstream` SHALL run the watch's check and print the same report, changing no file. It SHALL NOT be part of `./gradlew check`, since it needs the network.

#### Scenario: Before a release
- **WHEN** a maintainer runs `./gradlew checkUpstream`
- **THEN** it prints the report the weekly run would post, and the working tree is unchanged

#### Scenario: Offline check
- **WHEN** `./gradlew check` runs without network access
- **THEN** it doesn't run the upstream comparison

### Requirement: A bump takes upstream files verbatim
Moving a source to a new pin SHALL copy each vendored file unedited from upstream at that pin and update the entry's pin and file hashes in the same step. An agent working in the repository SHALL be refused when it edits a vendored file directly, and pointed to the bump.

#### Scenario: Bumping Lexicon Community
- **WHEN** a maintainer bumps Lexicon Community to a new commit
- **THEN** every vendored file under `lexicons/community/lexicon/` equals the upstream file at that commit, and the manifest's pin and hashes name it

#### Scenario: An agent edits a vendored file
- **WHEN** an agent tries to edit `lexicons/space/for-my/activity.json`
- **THEN** the edit is refused with a pointer to the bump
