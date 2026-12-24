# graph/recent-searches Specification

## Purpose

Lets an athlete get back to people they searched for, from Find athletes before typing, kept on their device only.

## Requirements

### Requirement: Recent searches are kept on the device
Opening an account from search results, or from a recent search, SHALL record it as the signed-in account's most recent search, on the device only. At most 20 SHALL be kept per account, dropping the oldest. An account already recorded SHALL move to the top rather than appear twice. Recent searches SHALL NOT be written to the PDS, the AppView or any space.

#### Scenario: Opening a result
- **WHEN** alice searches "bo" and opens bob's profile
- **THEN** bob is at the top of her recent searches

#### Scenario: The cap
- **WHEN** alice has 20 recent searches and opens a 21st account from search
- **THEN** it is first and the oldest is gone

#### Scenario: Searched again
- **WHEN** alice opens carol from her recent searches
- **THEN** carol moves to the top and is listed once

### Requirement: Recent searches show before typing
While the search field is empty, Find athletes SHALL list the recent searches, newest first, as person rows without a latest activity, under Recent with Clear. Each SHALL have a remove action. Clear SHALL remove them all. With none, Find athletes SHALL show its existing prompt. Typing SHALL replace them with results.

#### Scenario: Opening Find athletes
- **WHEN** alice opens Find athletes with bob and carol recent
- **THEN** Recent lists bob then carol, with Clear

#### Scenario: Removing one
- **WHEN** alice removes carol from Recent
- **THEN** only bob is listed

#### Scenario: None yet
- **WHEN** alice opens Find athletes with no recent searches
- **THEN** Find athletes shows its prompt

### Requirement: Recent searches belong to one account
Recent searches SHALL be kept per signed-in account, and signing out SHALL delete that account's recent searches.

#### Scenario: Another account
- **WHEN** alice signs out and bob signs in on the same device
- **THEN** bob's Find athletes shows none of alice's recent searches

### Requirement: A blocked account leaves recent searches
A recent search for an account the athlete has blocked, or who blocks them, SHALL NOT be shown.

#### Scenario: Blocked after searching
- **WHEN** alice searched for dave and then blocks him
- **THEN** dave isn't in her recent searches
