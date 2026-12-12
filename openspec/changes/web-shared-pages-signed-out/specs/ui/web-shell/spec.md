## ADDED Requirements

### Requirement: A shared page signed out sits in the signed-out frame
On the web, a signed-out page (`feed/signed-out-pages`) SHALL sit in the signed-out frame: the signed-out header (Sign in and Create an account), the page's heading in the sky over the default ranges, and the site footer. An activity's sky SHALL hold its title over the author line (avatar, name, handle and date); a post's SHALL read the author's name. The header's Sign in and Create an account SHALL go to the front page.

#### Scenario: Shared ride, wide
- **WHEN** a visitor who isn't signed in opens alice's Public ride in a 1440dp window
- **THEN** the header shows the mark, Sign in and Create an account, the sky reads the ride's title over "Alice Reyes · @alice.test" and its date, and the footer ends the page

#### Scenario: Shared ride, narrow
- **WHEN** the visitor opens it in a 390dp window
- **THEN** the header shows the mark and a Sign in pill, and the footer folds to one line

### Requirement: Signed-out pages aren't indexed
Every page of the web app SHALL tell search engines not to index it (`noindex`), and a shared page SHALL draw no link-preview card.

#### Scenario: Crawler
- **WHEN** a search engine fetches a link to alice's Public ride
- **THEN** the page it gets says `noindex`
