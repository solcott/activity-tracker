# ui/settings-search Specification

## Purpose

Lets an athlete find any setting in Settings by typing, and change it right in the results, on every platform.

## Requirements

### Requirement: Settings can be searched
The Settings list SHALL open with a search field. Typing SHALL list every setting in Settings and its pages whose name or what it controls has a word starting with what was typed, ignoring case and accents, in the shown language. An empty field SHALL show the list as usual.

#### Scenario: Searching heart
- **WHEN** alice types "heart" in Settings
- **THEN** the results include Heart rate under Activity defaults and the heart rate zones and thresholds under Training zones

#### Scenario: Nothing matches
- **WHEN** alice types "xyz"
- **THEN** Settings says no setting matches and offers to clear the search

### Requirement: Matches are grouped by their page
Search results SHALL be grouped under the name of the page each setting is on, in the order the pages have in the list. A match that is itself a page SHALL open that page.

#### Scenario: Two pages
- **WHEN** alice searches "zones"
- **THEN** Privacy zones and Training zones show as their own groups, each opening its page

### Requirement: A match can be changed in place
A match that is a choice, a switch or a value SHALL be drawn as that setting, showing its current value, and SHALL be changeable in the results. A change there SHALL save, be capped, wait for sign-in again and report a failure exactly as it does on its page.

#### Scenario: Heart rate from search
- **WHEN** alice searches "heart" and sets Heart rate to Only me in the results
- **THEN** her Heart rate default is saved as Only me, and Activity defaults shows Only me

#### Scenario: Capped in search
- **WHEN** alice's new activities are Followers and she opens Start time in the results
- **THEN** Public is shown unavailable with the reason the page gives

#### Scenario: Session can't choose
- **WHEN** alice's session must sign in again for her spaces and she searches "heart"
- **THEN** the match shows the sign-in-again note and can't be changed
