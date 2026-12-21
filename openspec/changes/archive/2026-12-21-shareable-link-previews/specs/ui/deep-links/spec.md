# Spec Delta

## ADDED Requirements

### Requirement: A shared link is the canonical https link
A link the app hands out SHALL be the page's canonical path (Every linkable page has one path) on the AppView's public host, the one form every platform opens and link previews answer, so the same page always has the same shared link.

#### Scenario: Written from a handle
- **WHEN** a page opened from `/profile/alice.bsky.social/activity/3kx` is shared
- **THEN** the shared link is `https://<appview host>/profile/<alice's DID>/activity/3kx`

#### Scenario: Opened on a phone with the app
- **WHEN** a shared link is tapped on a phone with the app installed
- **THEN** the app opens the page
