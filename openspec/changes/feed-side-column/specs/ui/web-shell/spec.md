# Spec Delta

## ADDED Requirements

### Requirement: Wide pages line up with their heading
From 840dp wide, every web page's content SHALL start at its heading's left edge inside the shell's page width, not centred in it; a page with no side column SHALL leave the right of the page empty. Under 840dp content SHALL stay centred as before.

#### Scenario: Leaderboards
- **WHEN** alice opens a segment's leaderboard in a 1,280dp-wide window
- **THEN** the board's rows start under the heading's first letter, and the right of the page is empty

#### Scenario: A narrow window
- **WHEN** the window is 760dp wide
- **THEN** the content is centred, as before

### Requirement: The web feed's side column
From 840dp wide, the web's own feed SHALL show a side column beside its cards, as wide as the page leaves beside them: Your week (a compact dusk card with the week's time and mini bars, opening Goals), Your clubs (each club's logo and name, opening its page), Coming up and Find athletes (`feed/feed-cards`). It SHALL rise with the sky as the page scrolls, then stay in view under the header.

#### Scenario: The web feed
- **WHEN** alice opens the feed in a 1,280dp-wide window
- **THEN** Your week, Your clubs, Coming up and Find athletes stand right of the cards, clear of the sky's ranges

#### Scenario: Scrolled
- **WHEN** alice scrolls the feed until the sky has gone
- **THEN** the column stays under the header while the cards scroll past

### Requirement: The scrolled header shows the feed's filters
Once the feed's sky has scrolled away, the header SHALL show the feed's filters as one button after the title, naming both ("All types · Any time"), opening the same choices the sky's filters do. Choosing one SHALL change the feed as the sky's filters do. With the sky back in view the button SHALL go.

#### Scenario: Changing the type while scrolled
- **WHEN** alice, scrolled past the sky, opens "All types · Any time" and chooses Ride
- **THEN** the feed shows rides and the button reads "Ride · Any time"
