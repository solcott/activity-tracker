# Spec Delta

## ADDED Requirements

### Requirement: Every list of activities and posts draws the feed card
Every page that lists activities or posts (the feed, a profile's activities and posts, an import batch, a post's quotes) SHALL draw each as the card `feed/feed-cards` describes, from one shared card per platform, never a page's own. A page whose cards offer no Like (an import batch) SHALL leave Like out of the same card rather than draw another.

#### Scenario: Profile and feed alike
- **WHEN** alice's ride shows on bob's feed and on alice's profile
- **THEN** both cards open with the same mosaic and show the same author line, title, figures and action row

#### Scenario: Import batch
- **WHEN** an import batch lists its activities
- **THEN** each is the feed card without Like
